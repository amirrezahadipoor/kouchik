package ir.kuchik.core.data

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import ir.kuchik.core.data.store.MediaStoreSaver
import ir.kuchik.core.data.store.NamingContext
import ir.kuchik.core.data.store.NamingPattern
import ir.kuchik.core.media.hasRoomFor
import ir.kuchik.core.media.MediaBytes
import ir.kuchik.core.media.toReason
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.VideoPlan
import ir.kuchik.core.model.Reason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.File

class VideoExportWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        MediaGraph.ensure(applicationContext)
        val repo = MediaGraph.jobs
        val notifier = MediaGraph.notifications
        val engine = MediaGraph.videos
        val saver = MediaGraph.saver
        val preferences = MediaGraph.settings.settings.first()
        notifier.applySettings(preferences.language.tag, preferences.persianDigits)
        notifier.ensureChannels()

        val jobId = inputData.getLong(KEY_JOB_ID, -1L)
        val job = repo.find(jobId) ?: return Result.failure()
        val params = job.params as? Params.Video ?: return Result.failure()
        val title = applicationContext.getString(R.string.export_title)

        val output = File(applicationContext.cacheDir, "kuchik_video_${job.id}.mp4")
        val startedAt = System.currentTimeMillis()

        if (!hasRoomFor(params.targetBytes ?: 0L)) {
            repo.markFailed(job.id, Reason.NO_SPACE)
            return Result.failure()
        }

        // Cheapest correct answer first: some clips are already smaller than
        // anything we could honestly produce. Say so instead of re-encoding for
        // 40 seconds and handing back a bigger file (P0-1).
        val info = runCatching { engine.probe(job.uri) }.getOrNull()
        if (info != null && VideoPlan.alreadySmall(info, params)) {
            repo.markSkipped(job.id, info.bytes, Reason.ALREADY_OPTIMAL)
            notifier.keptOriginalTitle(applicationContext.getString(R.string.export_kept_title))
            return Result.success()
        }

        var lastUpdate = 0L
        return try {
            setForeground(foreground(title, null, null))
            engine.compress(job, output).collect { progress ->
                val now = System.currentTimeMillis()
                if (now - lastUpdate >= PROGRESS_INTERVAL_MS) {
                    lastUpdate = now
                    repo.markProgress(job.id, progress)
                    val eta = if (progress > 0.03f) {
                        ((now - startedAt) / progress * (1f - progress)).toLong()
                    } else {
                        null
                    }
                    setForeground(foreground(title, progress, eta))
                }
                if (MediaGraph.thermal.isCritical) throw ThermalPause()
            }
            val before = MediaBytes.of(applicationContext, job.uri)
            // Same promise for video: never hand back something bigger.
            if (before > 0 && output.length() >= (before * KEEP_MARGIN).toLong()) {
                repo.markSkipped(job.id, before, Reason.NOT_SMALLER)
                notifier.keptOriginalTitle(applicationContext.getString(R.string.export_kept_title))
                return Result.success()
            }
            val name = NamingPattern.format(
                pattern = NamingPattern.DEFAULT,
                context = NamingContext(
                    originalName = NamingPattern.baseName(applicationContext, job.uri),
                    index = 0,
                    preset = "video",
                ),
                extension = "mp4",
            )
            val saved = saver.save(output, name, "video/mp4", isVideo = true)
            repo.markDone(
                id = job.id,
                out = saved.uri,
                before = before,
                after = saved.sizeBytes,
                ms = System.currentTimeMillis() - startedAt,
            )
            notifier.clearProgress()
            notifier.completed(
                title = applicationContext.getString(R.string.export_done_title),
                text = notifier.sizeSavedText(saved.sizeBytes),
                shareIntent = notifier.shareIntent(saved.uri, "video/mp4"),
                openIntent = notifier.viewIntent(saved.uri, "video/mp4"),
            )
            Result.success()
        } catch (pause: ThermalPause) {
            repo.markFailed(job.id, Reason.THERMAL)
            setForeground(foreground(title, null, null, paused = true))
            Result.retry()
        } catch (cancel: CancellationException) {
            repo.markFailed(job.id, Reason.CANCELLED)
            notifier.clearProgress()
            throw cancel
        } catch (error: Throwable) {
            repo.markFailed(job.id, error.toReason())
            notifier.clearProgress()
            Result.failure()
        } finally {
            output.delete()
        }
    }

    private fun foreground(
        title: String,
        progress: Float?,
        etaMs: Long?,
        paused: Boolean = false,
    ): ForegroundInfo {
        val notifier = MediaGraph.notifications
        val notification = if (paused) {
            notifier.paused(title)
        } else {
            notifier.progress(
                title = title,
                progress = progress,
                etaMs = etaMs,
                cancelIntent = notifier.cancelIntent(id.toString()),
                openIntent = null,
            )
        }
        val type = when {
            Build.VERSION.SDK_INT >= 35 -> ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROCESSING
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            else -> 0
        }
        return if (type == 0) {
            ForegroundInfo(ExportNotifications.PROGRESS_ID, notification)
        } else {
            ForegroundInfo(ExportNotifications.PROGRESS_ID, notification, type)
        }
    }

    private class ThermalPause : Exception()

    companion object {
        const val KEY_JOB_ID = "job_id"
        private const val KEEP_MARGIN = 0.98
        private const val PROGRESS_INTERVAL_MS = 500L
    }
}
