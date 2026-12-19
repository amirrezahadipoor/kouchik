package ir.kuchik.feature.video

import androidx.compose.runtime.Immutable
import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.media.VideoEngine
import ir.kuchik.core.model.AudioMode
import ir.kuchik.core.model.JobPriority
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.VidCodec
import ir.kuchik.core.model.VideoInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class VideoViewModel(
    private val videos: VideoEngine,
    private val queue: JobQueue,
    private val uri: Uri,
    private val settings: SettingsStore,
) : ViewModel() {

    @Immutable
    data class UiState(
        val info: VideoInfo? = null,
        val codec: VidCodec = VidCodec.H264,
        val height: Int = 1080,
        val kbps: Int = 4_000,
        val audio: AudioMode = AudioMode.AAC_96,
        val speed: Float = 1f,
        val hdrToSdr: Boolean = false,
        val estimate: Long? = null,
        val pro: Boolean = false,
        val busy: Boolean = false,
        val error: Reason? = null,
        val resultIds: String? = null,
    )

    sealed interface Intent {
        data class Codec(val value: VidCodec) : Intent
        data class Height(val value: Int) : Intent
        data class Bitrate(val value: Int) : Intent
        data class Audio(val value: AudioMode) : Intent
        data class Speed(val value: Float) : Intent
        data class HdrToSdr(val value: Boolean) : Intent
        data object Compress : Intent
        data object Consumed : Intent
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var estimateJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching {
                val stored = settings.settings.first()
                val info = videos.probe(uri)
                val base = Presets.video(stored.defaultPreset)
                _state.update {
                    it.copy(
                        info = info,
                        pro = stored.proMode,
                        codec = base.codec,
                        height = base.height ?: info.height,
                        kbps = base.videoKbps ?: 4_000,
                        audio = base.audio,
                        hdrToSdr = info.isHdr,
                    )
                }
                scheduleEstimate()
            }.onFailure { _state.update { s -> s.copy(error = Reason.CORRUPT_FILE) } }
        }
    }

    fun onIntent(intent: Intent) {
        when (intent) {
            is Intent.Codec -> update { it.copy(codec = intent.value) }
            is Intent.Height -> update { it.copy(height = intent.value) }
            is Intent.Bitrate -> {
                _state.update { it.copy(kbps = intent.value) }
                scheduleEstimate()
            }

            is Intent.Audio -> update { it.copy(audio = intent.value) }
            is Intent.Speed -> update { it.copy(speed = intent.value) }
            is Intent.HdrToSdr -> update { it.copy(hdrToSdr = intent.value) }
            Intent.Compress -> compress()
            Intent.Consumed -> _state.update { it.copy(resultIds = null) }
        }
    }

    fun params(): Params.Video {
        val current = _state.value
        return Params.Video(
            codec = current.codec,
            height = current.height,
            videoKbps = current.kbps,
            audio = current.audio,
            speed = current.speed,
            hdrToSdr = current.hdrToSdr,
        )
    }

    private fun update(block: (UiState) -> UiState) {
        _state.update(block)
        scheduleEstimate()
    }

    private fun scheduleEstimate() {
        val info = _state.value.info ?: return
        estimateJob?.cancel()
        estimateJob = viewModelScope.launch {
            delay(DEBOUNCE)
            val estimate = runCatching { videos.estimate(info, params()) }.getOrNull()
            _state.update { it.copy(estimate = estimate) }
        }
    }

    private fun compress() {
        if (_state.value.busy) return
        viewModelScope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching { queue.enqueue(listOf(uri), params(), JobPriority.USER) }
                .onSuccess { ids ->
                    _state.update { it.copy(busy = false, resultIds = ids.joinToString(",")) }
                }
                .onFailure { _state.update { s -> s.copy(busy = false, error = Reason.UNKNOWN) } }
        }
    }

    companion object {
        private const val DEBOUNCE = 200L

        fun factory(context: Context, uri: String): ViewModelProvider.Factory {
            val app = context.applicationContext
            val parsed = Uri.parse(uri)
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    VideoViewModel(
                        videos = MediaGraph.videos,
                        queue = MediaGraph.queue,
                        uri = parsed,
                        settings = MediaGraph.settings,
                    )
                }
            }
        }
    }
}
