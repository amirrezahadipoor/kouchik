package ir.kuchik.feature.home

import androidx.compose.runtime.Immutable
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.JobRepository
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.media.ImageEngine
import ir.kuchik.core.media.VideoEngine
import ir.kuchik.core.model.AutoShrink
import ir.kuchik.core.model.JobPriority
import ir.kuchik.core.data.Progress
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val context: Context,
    private val queue: JobQueue,
    repo: JobRepository,
    private val images: ImageEngine,
    private val videos: VideoEngine,
    private val settings: SettingsStore,
) : ViewModel() {

    @Immutable
    data class UiState(
        val preset: String = PresetId.BALANCED,
        val savedBytes: Long = 0,
        val activeJobs: Int = 0,
        /** 0..1 across all active jobs, from the same source the queue uses. */
        val progress: Float = 0f,
        val measurable: Boolean = false,
        val busy: Boolean = false,
        val skipped: Int = 0,
        /**
         * null = we have not read the setting yet. Rendering either screen before
         * that is what made the home page flash for a frame on every cold start,
         * and a flash on the first screen of the app reads as a bug (V8).
         */
        val onboarding: Boolean? = null,
        val resultIds: String? = null,
        val singleImage: String? = null,
        val singleVideo: String? = null,
        val pro: Boolean = false,
    )

    sealed interface Intent {
        data class Images(val uris: List<Uri>) : Intent
        data class Videos(val uris: List<Uri>) : Intent
        data class Shared(val uris: List<Uri>) : Intent
        data class Preset(val id: String) : Intent
        data object FinishOnboarding : Intent
        data object Consumed : Intent
    }

    /** Four flows, one snapshot: `combine` has no 4-arg variant with a data class. */
    private data class Quad(
        val settings: AppSettings,
        val jobs: List<Job>,
        val total: Long,
        val live: Map<Long, Float>,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settings.settings,
                repo.observeJobs(),
                repo.observeTotalSaved(),
                queue.liveProgress,
            ) { s, jobs, total, live -> Quad(s, jobs, total, live) }
                .collect { (settings, jobs, total, live) ->
                    _state.update {
                        it.copy(
                            preset = settings.defaultPreset,
                            savedBytes = total,
                            onboarding = !settings.onboarded,
                            pro = settings.proMode,
                            activeJobs = Progress.activeCount(jobs),
                            progress = Progress.overall(jobs, live),
                            measurable = jobs.any { job ->
                                job.state is JobState.Running &&
                                    (live[job.id] ?: (job.state as JobState.Running).p) > 0f
                            },
                        )
                    }
                }
        }
    }

    fun onIntent(intent: Intent) {
        when (intent) {
            is Intent.Images -> acceptImages(intent.uris)
            is Intent.Videos -> acceptVideos(intent.uris)
            is Intent.Shared -> acceptShared(intent.uris)
            is Intent.Preset -> viewModelScope.launch { settings.setDefaultPreset(intent.id) }
            Intent.FinishOnboarding -> viewModelScope.launch { settings.setOnboarded(true) }
            Intent.Consumed -> _state.update {
                it.copy(resultIds = null, singleImage = null, singleVideo = null)
            }
        }
    }

    private fun acceptImages(uris: List<Uri>) = viewModelScope.launch {
        if (uris.size == 1) {
            _state.update { it.copy(singleImage = uris.first().toString()) }
            return@launch
        }
        val preset = _state.value.preset
        val keep = uris.filterNot { uri ->
            runCatching { images.probe(uri) }.getOrNull()
                ?.let { AutoShrink.skipImage(it.bytes, it.longSide) } ?: false
        }
        val skipped = uris.size - keep.size
        if (keep.isEmpty()) {
            _state.update { it.copy(skipped = skipped) }
            return@launch
        }
        _state.update { it.copy(busy = true, skipped = skipped) }
        val ids = queue.enqueue(keep, Presets.image(preset), JobPriority.USER)
        _state.update { it.copy(busy = false, resultIds = ids.joinToString(",")) }
    }

    private fun acceptVideos(uris: List<Uri>) = viewModelScope.launch {
        if (uris.size == 1) {
            _state.update { it.copy(singleVideo = uris.first().toString()) }
            return@launch
        }
        val preset = _state.value.preset
        val keep = uris.filterNot { uri ->
            runCatching { videos.probe(uri) }.getOrNull()
                ?.let { AutoShrink.skipVideo(it.bytes, it.height) } ?: false
        }
        val skipped = uris.size - keep.size
        if (keep.isEmpty()) {
            _state.update { it.copy(skipped = skipped) }
            return@launch
        }
        _state.update { it.copy(busy = true, skipped = skipped) }
        val ids = queue.enqueue(keep, Presets.video(preset), JobPriority.USER)
        _state.update { it.copy(busy = false, resultIds = ids.joinToString(",")) }
    }

    private fun acceptShared(uris: List<Uri>) = viewModelScope.launch {
        val preset = _state.value.preset
        val imageIds = mutableListOf<Long>()
        val videoIds = mutableListOf<Long>()
        val images = mutableListOf<Uri>()
        val videos = mutableListOf<Uri>()
        uris.forEach { uri ->
            when (context.contentResolver.getType(uri)?.substringBefore('/')) {
                "image" -> images += uri
                "video" -> videos += uri
            }
        }
        _state.update { it.copy(busy = true) }
        if (images.isNotEmpty()) imageIds += queue.enqueue(images, Presets.image(preset), JobPriority.USER)
        if (videos.isNotEmpty()) videoIds += queue.enqueue(videos, Presets.video(preset), JobPriority.USER)
        val ids = imageIds + videoIds
        _state.update {
            it.copy(busy = false, resultIds = if (ids.isEmpty()) null else ids.joinToString(","))
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    HomeViewModel(
                        context = app,
                        queue = MediaGraph.queue,
                        repo = MediaGraph.jobs,
                        images = MediaGraph.images,
                        videos = MediaGraph.videos,
                        settings = MediaGraph.settings,
                    )
                }
            }
        }
    }
}
