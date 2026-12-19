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
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.summary
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.ResultSummary
import kotlinx.coroutines.flow.SharingStarted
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
    private val ids: Set<Long>,
) : ViewModel() {

    @Immutable
    data class UiState(
        val summary: ResultSummary = ResultSummary(),
        val jobs: List<Job> = emptyList(),
        val files: List<ResultFile> = emptyList(),
        val running: Boolean = false,
    )

    val state = repo.observeJobs()
        .map { list -> list.filter { it.id in ids } }
        .map { jobs ->
            UiState(
                summary = jobs.summary(),
                jobs = jobs,
                files = jobs.mapNotNull { job -> job.toResultFile() },
                running = jobs.any { it.state is JobState.Queued || it.state is JobState.Running },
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
                        ids = ids,
                    )
                }
            }
        }
    }
}
