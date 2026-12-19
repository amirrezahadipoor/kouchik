package ir.kuchik.feature.queue

import androidx.compose.runtime.Immutable
import android.content.Context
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

class ResultViewModel(repo: JobRepository, ids: Set<Long>) : ViewModel() {

    @Immutable
    data class UiState(
        val summary: ResultSummary = ResultSummary(),
        val jobs: List<Job> = emptyList(),
        val running: Boolean = false,
    )

    val state = repo.observeJobs()
        .map { list -> list.filter { it.id in ids } }
        .map { jobs ->
            UiState(
                summary = jobs.summary(),
                jobs = jobs,
                running = jobs.any { it.state is JobState.Queued || it.state is JobState.Running },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    companion object {
        fun factory(context: Context, jobIds: String): ViewModelProvider.Factory {
            val app = context.applicationContext
            val ids = jobIds.split(',').mapNotNull(String::toLongOrNull).toSet()
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    ResultViewModel(MediaGraph.jobs, ids)
                }
            }
        }
    }
}
