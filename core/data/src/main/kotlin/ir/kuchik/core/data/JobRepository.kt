package ir.kuchik.core.data

import android.net.Uri
import ir.kuchik.core.data.db.JobDao
import ir.kuchik.core.data.db.JobEntity
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.SpaceStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class JobRepository(
    private val dao: JobDao,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    },
) {

    fun observeJobs(): Flow<List<Job>> = dao.observeAll().map { list -> list.map(::toJob) }

    fun observeTotalSaved(): Flow<Long> = dao.observeTotalSaved().map { it ?: 0L }

    fun observeStats(): Flow<SpaceStats> = dao.observeStats()

    suspend fun add(uri: Uri, params: Params, priority: Int = 0, createdAt: Long = System.currentTimeMillis()): Long {
        val encoded = json.encodeToString(Params.serializer(), params)
        return dao.insert(
            JobEntity(
                uri = uri.toString(),
                paramsJson = encoded,
                state = STATE_QUEUED,
                createdAt = createdAt,
                priority = priority,
            ),
        )
    }

    suspend fun find(id: Long): Job? = dao.find(id)?.let(::toJob)

    suspend fun requeueStale() = dao.requeueStale()

    suspend fun updateUri(id: Long, uri: Uri) = dao.updateUri(id, uri.toString())

    /** Sources that a queued or running job still needs; the inbox sweep protects them. */
    suspend fun liveUris(): List<String> = dao.liveUris()

    suspend fun queued(): List<Job> = dao.queued().map(::toJob)

    suspend fun markProgress(id: Long, progress: Float) =
        dao.updateProgress(id, STATE_RUNNING, progress)

    suspend fun markDone(id: Long, out: Uri, before: Long, after: Long, ms: Long) {
        val current = dao.find(id) ?: return
        dao.upsert(
            listOf(
                current.copy(
                    state = STATE_DONE,
                    progress = 1f,
                    outUri = out.toString(),
                    before = before,
                    after = after,
                    ms = ms,
                ),
            ),
        )
    }

    /**
     * Nothing was written on purpose: the original file is the best answer we can
     * honestly give. Recorded as its own state so the queue can say so calmly and
     * so the saved-bytes statistics never count it (P0-1).
     */
    suspend fun markSkipped(id: Long, bytes: Long, reason: Reason) {
        val current = dao.find(id) ?: return
        dao.upsert(
            listOf(
                current.copy(
                    state = STATE_SKIPPED,
                    reason = reason.name,
                    progress = 1f,
                    outUri = null,
                    before = bytes,
                    after = bytes,
                    ms = 0,
                ),
            ),
        )
    }

    suspend fun markFailed(id: Long, reason: Reason) {
        val current = dao.find(id) ?: return
        dao.upsert(
            listOf(
                current.copy(
                    state = STATE_FAILED,
                    reason = reason.name,
                    progress = 0f,
                ),
            ),
        )
    }

    suspend fun purgeOlderThan(millis: Long) = dao.purgeDone(System.currentTimeMillis() - millis)

    private fun toJob(entity: JobEntity): Job {
        val params = runCatching {
            json.decodeFromString(Params.serializer(), entity.paramsJson)
        }.getOrNull() ?: return Job(
            id = entity.id,
            uri = Uri.parse(entity.uri),
            params = Params.Image(),
            state = JobState.Failed(Reason.CORRUPT_FILE),
        )
        val state = when (entity.state) {
            STATE_RUNNING -> JobState.Running(entity.progress)
            STATE_DONE -> JobState.Done(
                out = Uri.parse(entity.outUri.orEmpty()),
                before = entity.before,
                after = entity.after,
                ms = entity.ms,
            )

            STATE_FAILED -> JobState.Failed(
                entity.reason?.let { name -> Reason.entries.firstOrNull { it.name == name } }
                    ?: Reason.UNKNOWN,
            )

            STATE_SKIPPED -> JobState.Skipped(
                bytes = entity.before,
                reason = entity.reason?.let { name -> Reason.entries.firstOrNull { it.name == name } }
                    ?: Reason.ALREADY_OPTIMAL,
            )

            else -> JobState.Queued
        }
        return Job(
            id = entity.id,
            uri = Uri.parse(entity.uri),
            params = params,
            state = state,
            priority = entity.priority,
        )
    }

    companion object {
        const val STATE_QUEUED = "QUEUED"
        const val STATE_RUNNING = "RUNNING"
        const val STATE_DONE = "DONE"
        const val STATE_FAILED = "FAILED"
        const val STATE_SKIPPED = "SKIPPED"
    }
}
