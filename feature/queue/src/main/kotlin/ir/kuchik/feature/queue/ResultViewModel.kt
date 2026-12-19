package ir.kuchik.feature.queue

import androidx.compose.runtime.Immutable
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.Progress
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.summary
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.ResultSummary
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** One finished file, with the name and type it really has on disk. */
@Immutable
data class ResultFile(
    val id: Long,
    val uri: Uri,
    val name: String,
    val mime: String,
    val bytes: Long,
)

class ResultViewModel(
    private val repo: JobRepository,
    private val resolver: ContentResolver,
    private val queue: JobQueue,
    private val ids: Set<Long>,
) : ViewModel() {

    @Immutable
    data class UiState(
        val summary: ResultSummary = ResultSummary(),
        val jobs: List<Job> = emptyList(),
        val files: List<ResultFile> = emptyList(),
        val running: Boolean = false,
        /** Real progress of the jobs this screen is watching, 0..1. */
        val progress: Float = 0f,
        /** At least one job is running and has reported a number. */
        val measurable: Boolean = false,
    )

    val state = combine(repo.observeJobs(), queue.liveProgress) { all, live ->
        all.filter { it.id in ids } to live
    }
        .map { (jobs, live) ->
            UiState(
                summary = jobs.summary(),
                jobs = jobs,
                files = jobs.mapNotNull { job -> job.toResultFile() },
                running = Progress.activeCount(jobs) > 0,
                progress = Progress.overall(jobs, live),
                measurable = jobs.any { job ->
                    job.state is JobState.Running && (live[job.id] ?: (job.state as JobState.Running).p) > 0f
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    /**
     * The name comes from the media database, not from the URI, because a
     * MediaStore URI only carries an id - and a result list that says
     * "images/1042" is worse than no list at all (P0-11).
     */
    private suspend fun Job.toResultFile(): ResultFile? {
        val done = state as? JobState.Done ?: return null
        if (done.out.toString().isBlank()) return null
        val display = withContext(Dispatchers.IO) {
            val name = runCatching {
                resolver.query(
                    done.out,
                    arrayOf(OpenableColumns.DISPLAY_NAME),
                    null,
                    null,
                    null,
                )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
            }.getOrNull()
            val type = runCatching { resolver.getType(done.out) }.getOrNull()
            (name ?: done.out.lastPathSegment ?: "") to type
        }
        return ResultFile(
            id = id,
            uri = done.out,
            name = display.first,
            mime = display.second ?: "application/octet-stream",
            bytes = done.after,
        )
    }

    companion object {
        fun factory(context: Context, jobIds: String): ViewModelProvider.Factory {
            val app = context.applicationContext
            val ids = jobIds.split(',').mapNotNull(String::toLongOrNull).toSet()
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    ResultViewModel(
                        repo = MediaGraph.jobs,
                        resolver = app.contentResolver,
                        queue = MediaGraph.queue,
                        ids = ids,
                    )
                }
            }
        }
    }
}
