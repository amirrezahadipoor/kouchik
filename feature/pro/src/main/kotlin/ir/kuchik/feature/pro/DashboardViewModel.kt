package ir.kuchik.feature.pro

import androidx.compose.runtime.Immutable
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.SpaceStats
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class DashboardViewModel(repo: JobRepository) : ViewModel() {

    @Immutable
    data class UiState(
        val stats: SpaceStats = SpaceStats(),
        val recent: List<Job> = emptyList(),
        val active: Int = 0,
    )

    val state = combine(repo.observeStats(), repo.observeJobs()) { stats, jobs ->
        UiState(
            stats = stats,
            recent = jobs.filter { it.state is JobState.Done }.takeLast(RECENT).asReversed(),
            active = jobs.count { it.state is JobState.Queued || it.state is JobState.Running },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    companion object {
        private const val RECENT = 6

        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    DashboardViewModel(MediaGraph.jobs)
                }
            }
        }
    }
}
