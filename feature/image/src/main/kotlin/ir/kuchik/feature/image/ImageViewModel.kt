package ir.kuchik.feature.image

import androidx.compose.runtime.Immutable
import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.JobQueue
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.media.ImageEngine
import ir.kuchik.core.model.Corner
import ir.kuchik.core.model.ExifPolicy
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.JobPriority
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.WatermarkSpec
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ImageViewModel(
    private val images: ImageEngine,
    private val queue: JobQueue,
    private val uri: Uri,
    private val settings: SettingsStore,
) : ViewModel() {

    @Immutable
    data class UiState(
        val info: ImageInfo? = null,
        val quality: Int = 82,
        val estimate: Long? = null,
        val before: ImageBitmap? = null,
        val after: ImageBitmap? = null,
        val estimating: Boolean = false,
        val busy: Boolean = false,
        val error: Reason? = null,
        val resultIds: String? = null,
        val preset: String = PresetId.BALANCED,
        val pro: Boolean = false,
        val format: ImgFormat = ImgFormat.WEBP_LOSSY,
        val exif: ExifPolicy = ExifPolicy.STRIP_GPS,
        val watermark: String = "",
        val corner: Corner = Corner.BOTTOM_END,
    )

    sealed interface Intent {
        data class Quality(val value: Int) : Intent
        data class Preset(val id: String) : Intent
        data class Format(val value: ImgFormat) : Intent
        data class Exif(val value: ExifPolicy) : Intent
        data class Watermark(val text: String) : Intent
        data class Placement(val value: Corner) : Intent
        data object Compress : Intent
        data object Consumed : Intent
    }

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var estimateJob: Job? = null

    init {
        viewModelScope.launch {
            runCatching {
                val stored = settings.settings.first().defaultPreset
                _state.update { it.copy(preset = stored) }
                _state.update { it.copy(pro = settings.settings.first().proMode) }
                val info = images.probe(uri)
                val suggestion = images.suggest(uri)
                val quality = if (suggestion.lossless) 100 else suggestion.quality
                _state.update { it.copy(info = info, quality = quality) }
                val before = images.preview(uri, Params.Image(format = ImgFormat.PNG, quality = 100), 1200)
                _state.update { it.copy(before = before) }
                scheduleEstimate()
            }.onFailure { _state.update { s -> s.copy(error = Reason.CORRUPT_FILE) } }
        }
    }

    fun onIntent(intent: Intent) {
        when (intent) {
            is Intent.Quality -> {
                _state.update { it.copy(quality = intent.value) }
                scheduleEstimate()
            }

            is Intent.Preset -> {
                _state.update { it.copy(preset = intent.id) }
                scheduleEstimate()
            }

            is Intent.Format -> {
                _state.update { it.copy(format = intent.value) }
                scheduleEstimate()
            }

            is Intent.Exif -> _state.update { it.copy(exif = intent.value) }

            is Intent.Watermark -> {
                _state.update { it.copy(watermark = intent.text) }
                scheduleEstimate()
            }

            is Intent.Placement -> {
                _state.update { it.copy(corner = intent.value) }
                scheduleEstimate()
            }

            Intent.Compress -> compress()
            Intent.Consumed -> _state.update { it.copy(resultIds = null) }
        }
    }

    private fun params(): Params.Image {
        val current = _state.value
        val base = Presets.image(current.preset)
        return base.copy(
            quality = current.quality,
            format = current.format,
            exif = current.exif,
            watermark = current.watermark
                .takeIf { it.isNotBlank() }
                ?.let { WatermarkSpec(text = it.trim(), corner = current.corner) },
        )
    }

    private fun scheduleEstimate() {
        estimateJob?.cancel()
        estimateJob = viewModelScope.launch {
            _state.update { it.copy(estimating = true) }
            delay(DEBOUNCE)
            val current = params()
            val estimate = runCatching { images.estimate(uri, current) }.getOrNull()
            val after = runCatching { images.preview(uri, current, 1200) }.getOrNull()
            _state.update { it.copy(estimate = estimate, after = after, estimating = false) }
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
        private const val DEBOUNCE = 220L

        fun factory(context: Context, uri: String): ViewModelProvider.Factory {
            val app = context.applicationContext
            val parsed = Uri.parse(uri)
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    ImageViewModel(
                        images = MediaGraph.images,
                        queue = MediaGraph.queue,
                        uri = parsed,
                        settings = MediaGraph.settings,
                    )
                }
            }
        }
    }
}
