package ir.kuchik.core.data

import android.content.Context
import android.net.Uri
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.await
import androidx.work.workDataOf
import ir.kuchik.core.data.store.MediaStoreSaver
import ir.kuchik.core.data.store.NamingContext
import ir.kuchik.core.data.store.NamingPattern
import ir.kuchik.core.media.ImageEngine
import ir.kuchik.core.media.ImageResult
import ir.kuchik.core.media.MediaBytes
import ir.kuchik.core.media.ThermalMonitor
import ir.kuchik.core.media.toReason
import ir.kuchik.core.model.ImagePlan
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.JobPriority
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.MediaKind
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.Reason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import java.io.File
import java.util.PriorityQueue
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class JobQueue(
    private val context: Context,
    private val repo: JobRepository,
    private val images: ImageEngine,
    private val saver: MediaStoreSaver,
    private val thermal: ThermalMonitor,
    private val workManager: WorkManager,
    private val scope: CoroutineScope,
    private val presetName: String = "balanced",
) {

    private data class Entry(
        val id: Long,
        val kind: MediaKind,
        val priority: JobPriority,
        val order: Long,
    )

    private val signal = Channel<Unit>(Channel.CONFLATED)
    private val mutex = Mutex()
    private val severeGate = Mutex()
    private val pending = PriorityQueue(
        compareByDescending<Entry> { it.priority.weight }.thenBy { it.order },
    )
    private var order = 0L
    private val started = AtomicBoolean(false)
    private val running = ConcurrentHashMap<Long, Job>()
    private val workIds = ConcurrentHashMap<Long, UUID>()

    private val _live = MutableStateFlow<Map<Long, Float>>(emptyMap())
    val liveProgress: StateFlow<Map<Long, Float>> = _live.asStateFlow()

    private val imageSlots = Semaphore(
        thermal.imageConcurrency(Runtime.getRuntime().availableProcessors()).coerceAtLeast(1),
    )
    private val videoSlots = Semaphore(1)

    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            repo.requeueStale()
            repo.queued().forEach { job ->
                val kind = if (job.params is Params.Video) MediaKind.VIDEO else MediaKind.IMAGE
                val priority = JobPriority.entries.firstOrNull { it.weight == job.priority }
                    ?: JobPriority.BATCH
                mutex.withLock { pending.add(Entry(job.id, kind, priority, order++)) }
            }
            signal.trySend(Unit)
        }
        scope.launch {
            for (unit in signal) drain()
        }
    }

    suspend fun enqueue(
        uris: List<Uri>,
        params: Params,
        priority: JobPriority = JobPriority.USER,
    ): List<Long> {
        val kind = if (params is Params.Video) MediaKind.VIDEO else MediaKind.IMAGE
        val ids = uris.map { uri ->
            // 1) the row exists right away, so the queue reflects the pick instantly
            val id = repo.add(uri, params, priority.weight)
            // 2) copy the source into private storage while the picker grant is alive,
            //    then point the job at the copy. This is what makes a job survive a
            //    process death, a reboot or a WorkManager restart.
            val staged = Inbox.stage(context, uri)
            if (staged != uri) repo.updateUri(id, staged)
            // 3) only now can the job be picked up by the worker
            mutex.withLock { pending.add(Entry(id, kind, priority, order++)) }
            id
        }
        signal.trySend(Unit)
        return ids
    }

    suspend fun retry(id: Long) {
        val job = repo.find(id) ?: return
        val kind = if (job.params is Params.Video) MediaKind.VIDEO else MediaKind.IMAGE
        mutex.withLock {
            pending.add(Entry(id, kind, JobPriority.USER, order++))
        }
        signal.trySend(Unit)
    }

    private suspend fun drain() {
        while (true) {
            val entry = mutex.withLock { pending.poll() } ?: return
            val job = scope.launch {
                try {
                    when (entry.kind) {
                        MediaKind.IMAGE -> imageSlots.withPermit { runImage(entry.id) }
                        MediaKind.VIDEO -> videoSlots.withPermit { runVideo(entry.id) }
                    }
                } finally {
                    running.remove(entry.id)
                }
            }
            running[entry.id] = job
        }
    }

    fun cancel(id: Long) {
        scope.launch {
            mutex.withLock { pending.removeIf { it.id == id } }
            workIds.remove(id)?.let { workManager.cancelWorkById(it) }
            running.remove(id)?.cancel()
            // A job that finished while we were cancelling must keep its result.
            val current = repo.find(id) ?: return@launch
            if (current.state is JobState.Done) return@launch
            repo.markFailed(id, Reason.CANCELLED)
        }
    }

    private suspend fun runImage(id: Long) {
        if (thermal.isSevere) severeGate.withLock { processImage(id) } else processImage(id)
    }

    private suspend fun processImage(id: Long) {
        val job = repo.find(id) ?: return
        val params = job.params as? Params.Image ?: return
        while (thermal.isCritical) delay(2_000)
        val before = sizeOf(job.uri)
        val startedAt = System.currentTimeMillis()
        val output = File(context.cacheDir, "kuchik_img_$id.bin")
        try {
            setLive(id, 0f)
            repo.markProgress(id, 0.02f)
            val result = output.outputStream().buffered().use { stream ->
                images.compress(job.uri, params, stream) { progress -> setLive(id, progress) }
            }
            when (result) {
                is ImageResult.Skipped -> {
                    repo.markSkipped(id, result.bytes.takeIf { it > 0 } ?: before, result.reason)
                    return
                }

                is ImageResult.Written -> {
                    // The product promise: a compressed file is never bigger than
                    // the original. When the encode could not beat it, we keep the
                    // original and say why instead of shipping a worse file.
                    val forced = params.crop != null || params.rotation != 0 || params.watermark != null
                    if (ImagePlan.shouldKeepOriginal(before, result.bytes, forced)) {
                        repo.markSkipped(id, before, Reason.NOT_SMALLER)
                        return
                    }
                    // The name follows what was really encoded, not what was asked
                    // for: HEIC falls back to JPEG and WebP-lossless to PNG (P0-9).
                    val name = NamingPattern.format(
                        pattern = NamingPattern.DEFAULT,
                        context = NamingContext(
                            originalName = NamingPattern.baseName(context, job.uri),
                            index = 0,
                            preset = presetName,
                        ),
                        extension = result.format.extension,
                    )
                    val saved = saver.save(output, name, result.format.mime, isVideo = false)
                    repo.markDone(id, saved.uri, before, saved.sizeBytes, System.currentTimeMillis() - startedAt)
                }
            }
        } catch (cancel: CancellationException) {
            repo.markFailed(id, Reason.CANCELLED)
            throw cancel
        } catch (error: Throwable) {
            repo.markFailed(id, error.toReason())
        } finally {
            output.delete()
            setLive(id, null)
        }
    }

    private suspend fun runVideo(id: Long) {
        val request = OneTimeWorkRequestBuilder<VideoExportWorker>()
            .setInputData(workDataOf(VideoExportWorker.KEY_JOB_ID to id))
            .addTag(TAG_VIDEO)
            .build()
        workIds[id] = request.id
        try {
            workManager.enqueue(request).await()
            workManager.getWorkInfoByIdFlow(request.id).first { it?.state?.isFinished == true }
        } finally {
            workIds.remove(id)
        }
    }

    private fun setLive(id: Long, progress: Float?) {
        _live.value = if (progress == null) {
            _live.value - id
        } else {
            _live.value + (id to progress)
        }
    }

    private fun sizeOf(uri: Uri): Long = MediaBytes.of(context, uri)

    companion object {
        const val TAG_VIDEO = "kuchik_video"
    }
}

val ImgFormat.extension: String
    get() = when (this) {
        ImgFormat.JPEG -> "jpg"
        ImgFormat.PNG -> "png"
        ImgFormat.WEBP_LOSSY, ImgFormat.WEBP_LOSSLESS -> "webp"
        ImgFormat.HEIC -> "heic"
    }

val ImgFormat.mime: String
    get() = when (this) {
        ImgFormat.JPEG -> "image/jpeg"
        ImgFormat.PNG -> "image/png"
        ImgFormat.WEBP_LOSSY, ImgFormat.WEBP_LOSSLESS -> "image/webp"
        ImgFormat.HEIC -> "image/heic"
    }
