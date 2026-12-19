package ir.kuchik.feature.queue

import androidx.compose.runtime.Immutable
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class QueueViewModel(
    repo: JobRepository,
    private val queue: JobQueue,
) : ViewModel() {

    @Immutable
    data class UiState(
        val jobs: List<Job> = emptyList(),
        val live: Map<Long, Float> = emptyMap(),
    ) {
        val active: Int get() = jobs.count { it.state is JobState.Queued || it.state is JobState.Running }
    }

    val state = combine(repo.observeJobs(), queue.liveProgress) { jobs, live ->
        UiState(jobs = jobs.asReversed(), live = live)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun retry(id: Long) {
        viewModelScope.launch { queue.retry(id) }
    }

    fun cancel(id: Long) {
        queue.cancel(id)
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    QueueViewModel(MediaGraph.jobs, MediaGraph.queue)
                }
            }
        }
    }
}
