package ir.kuchik.feature.pro

import androidx.compose.runtime.Immutable
import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.data.WatchScheduler
import ir.kuchik.core.data.store.MediaStoreSaver
import ir.kuchik.core.media.AudioExtractor
import ir.kuchik.core.media.GifMaker
import ir.kuchik.core.media.PdfExporter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

class ToolsViewModel(
    private val context: Context,
    private val audio: AudioExtractor,
    private val gif: GifMaker,
    private val pdf: PdfExporter,
    private val saver: MediaStoreSaver,
    private val settings: SettingsStore,
    private val watch: WatchScheduler,
) : ViewModel() {

    enum class Tool { AUDIO, GIF, PDF }

    @Immutable
    data class UiState(
        val running: Tool? = null,
        val progress: Float = 0f,
        val messageRes: Int? = null,
        val watchEnabled: Boolean = false,
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            settings.settings.collect { current ->
                _state.update { it.copy(watchEnabled = current.watchEnabled) }
            }
        }
    }

    fun extractAudio(uri: Uri) = start(Tool.AUDIO) {
        val out = File(context.cacheDir, "kuchik_audio_${System.nanoTime()}.m4a")
        try {
            audio.extract(uri, out).collect { value -> progress(value) }
            saver.saveDocument(out, "kuchik_${System.currentTimeMillis()}.m4a", "audio/mp4")
        } finally {
            out.delete()
        }
        R.string.pro_tools_audio_done
    }

    fun makeGif(uri: Uri) = start(Tool.GIF) {
        val out = File(context.cacheDir, "kuchik_gif_${System.nanoTime()}.gif")
        try {
            gif.make(uri, out)
            saver.saveDocument(out, "kuchik_${System.currentTimeMillis()}.gif", "image/gif")
        } finally {
            out.delete()
        }
        R.string.pro_tools_gif_done
    }

    fun makePdf(uris: List<Uri>) = start(Tool.PDF) {
        val out = File(context.cacheDir, "kuchik_pdf_${System.nanoTime()}.pdf")
        try {
            pdf.export(uris, out) { value -> progress(value) }
            saver.saveDocument(out, "kuchik_${System.currentTimeMillis()}.pdf", "application/pdf")
        } finally {
            out.delete()
        }
        R.string.pro_tools_pdf_done
    }

    fun setWatch(enabled: Boolean) = viewModelScope.launch {
        settings.setWatchEnabled(enabled)
        if (enabled) {
            settings.setWatchSince(System.currentTimeMillis())
            watch.enable()
        } else {
            watch.disable()
        }
    }

    private fun progress(value: Float) {
        _state.update { it.copy(progress = value) }
    }

    private fun start(tool: Tool, block: suspend () -> Int) {
        if (_state.value.running != null) return
        viewModelScope.launch {
            _state.update { it.copy(running = tool, progress = 0f, messageRes = null) }
            val result = runCatching { block() }
            _state.update {
                it.copy(
                    running = null,
                    progress = 0f,
                    messageRes = result.getOrNull() ?: R.string.pro_tools_failed,
                )
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    ToolsViewModel(
                        context = app,
                        audio = MediaGraph.audio,
                        gif = MediaGraph.gif,
                        pdf = MediaGraph.pdf,
                        saver = MediaGraph.saver,
                        settings = MediaGraph.settings,
                        watch = MediaGraph.watch,
                    )
                }
            }
        }
    }
}
