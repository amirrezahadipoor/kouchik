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
import ir.kuchik.core.model.ImagePlan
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
        /** Output long side in pixels; null keeps the source resolution. */
        val maxSide: Int? = null,
        /** Byte budget in bytes; null = "no cap". */
        val targetBytes: Long? = null,
        /** The user moved a control, so we stop calling it a preset. */
        val custom: Boolean = false,
        val estimate: Long? = null,
        val before: ImageBitmap? = null,
        val after: ImageBitmap? = null,
        val estimating: Boolean = false,
        val busy: Boolean = false,
        val error: Reason? = null,
        val resultIds: String? = null,
        val preset: String = PresetId.BALANCED,
        val pro: Boolean = false,
        val format: ImgFormat = ImgFormat.JPEG,
        val exif: ExifPolicy = ExifPolicy.STRIP_GPS,
        val watermark: String = "",
        val corner: Corner = Corner.BOTTOM_END,
    )

    sealed interface Intent {
        data class Quality(val value: Int) : Intent
        data class Preset(val id: String) : Intent
        data class Format(val value: ImgFormat) : Intent
        data class TargetBytes(val value: Long?) : Intent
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
                val stored = settings.settings.first()
                val spec = Presets.spec(stored.defaultPreset)
                // The preset is the starting point, and it really drives the
                // controls: choosing "نهایت فشرده‌سازی" used to change nothing
                // because the state kept its own hard-coded 82/WEBP (P0-8).
                _state.update {
                    it.copy(
                        preset = spec.id,
                        pro = stored.proMode,
                        quality = spec.image.quality,
                        format = spec.image.format,
                        maxSide = spec.image.maxSide,
                        targetBytes = spec.imageTargetBytes,
                    )
                }
                val info = images.probe(uri)
                val suggestion = images.suggest(uri)
                if (!suggestion.lossless) {
                    // Nudge the quality towards what this particular photo can
                    // afford, never above what the preset allows.
                    val suggested = ImagePlan.clampQuality(
                        minOf(suggestion.quality, spec.image.quality),
                    )
                    _state.update { it.copy(quality = suggested) }
                }
                _state.update { it.copy(info = info) }
                val before = images.preview(uri, Params.Image(format = ImgFormat.PNG, quality = 100), 1200)
                _state.update { it.copy(before = before) }
                scheduleEstimate()
            }.onFailure { _state.update { s -> s.copy(error = Reason.CORRUPT_FILE) } }
        }
    }

    fun onIntent(intent: Intent) {
        when (intent) {
            is Intent.Quality -> {
                _state.update { it.copy(quality = ImagePlan.clampQuality(intent.value), custom = true) }
                scheduleEstimate()
            }

            is Intent.Preset -> {
                val spec = Presets.spec(intent.id)
                _state.update {
                    it.copy(
                        preset = spec.id,
                        custom = false,
                        quality = spec.image.quality,
                        format = spec.image.format,
                        maxSide = spec.image.maxSide,
                        targetBytes = spec.imageTargetBytes,
                    )
                }
                scheduleEstimate()
            }

            is Intent.TargetBytes -> {
                _state.update { it.copy(targetBytes = intent.value, custom = intent.value != null) }
                scheduleEstimate()
            }

            is Intent.Format -> {
                _state.update { it.copy(format = intent.value, custom = true) }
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
            quality = ImagePlan.clampQuality(current.quality),
            format = current.format,
            maxSide = current.maxSide,
            // A byte budget can never exceed the source, otherwise we would be
            // promising to make the file bigger (P0-1).
            targetBytes = ImagePlan.targetFor(current.info, current.targetBytes),
            exif = current.exif,
            watermark = current.watermark
                .takeIf { it.isNotBlank() }
                ?.let { WatermarkSpec(text = it.trim(), corner = current.corner) },
        )
    }

    /** True when the estimate shows no honest gain and the original will be kept. */
    fun willKeepOriginal(): Boolean {
        val current = _state.value
        val info = current.info ?: return false
        val estimate = current.estimate ?: return false
        return ImagePlan.shouldKeepOriginal(info.bytes, estimate, current.custom)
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
