package ir.kuchik.core.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import ir.kuchik.core.model.JobPriority
import ir.kuchik.core.model.MediaKind
import ir.kuchik.core.model.Presets
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

class WatchScheduler(private val context: Context) {

    fun enable() {
        val request = PeriodicWorkRequestBuilder<FolderWatchWorker>(
            PERIOD_MINUTES,
            TimeUnit.MINUTES,
        ).build()
        WorkManager.getInstance(context)
            .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }

    fun disable() {
        WorkManager.getInstance(context).cancelUniqueWork(NAME)
    }

    companion object {
        const val NAME = "kuchik_folder_watch"
        const val PERIOD_MINUTES = 30L
    }
}

class FolderWatchWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        MediaGraph.ensure(applicationContext)
        val settings = MediaGraph.settings.settings.first()
        if (!settings.watchEnabled) return Result.success()
        val now = System.currentTimeMillis()
        // First run after enabling: look back one period instead of silently doing nothing.
        val since = if (settings.watchSince > 0L) {
            settings.watchSince
        } else {
            now - TimeUnit.MINUTES.toMillis(WatchScheduler.PERIOD_MINUTES)
        }
        val uris = MediaGraph.albums.itemsSince(MediaKind.IMAGE, since, LIMIT)
        if (uris.isNotEmpty()) {
            MediaGraph.queue.enqueue(
                uris = uris,
                params = Presets.image(settings.defaultPreset),
                priority = JobPriority.WATCHED,
            )
        }
        MediaGraph.settings.setWatchSince(now)
        return Result.success()
    }

    private companion object {
        const val LIMIT = 25
    }
}
