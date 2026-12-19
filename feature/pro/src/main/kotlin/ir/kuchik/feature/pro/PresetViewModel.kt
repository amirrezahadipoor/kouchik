package ir.kuchik.feature.pro

import androidx.compose.runtime.Immutable
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.PresetRepository
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.model.CustomPreset
import ir.kuchik.core.model.Presets
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PresetViewModel(
    private val presets: PresetRepository,
    private val settings: SettingsStore,
) : ViewModel() {

    @Immutable
    data class Input(
        val name: String = "",
        val importText: String = "",
        val exported: String? = null,
        val imported: Int = 0,
        val failed: Boolean = false,
    )

    private val input = MutableStateFlow(Input())

    @Immutable
    data class UiState(
        val presets: List<CustomPreset> = emptyList(),
        val input: Input = Input(),
    )

    val state: StateFlow<UiState> = combine(presets.observe(), input) { list, current ->
        UiState(presets = list, input = current)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), UiState())

    fun setName(value: String) = input.update { it.copy(name = value) }

    fun setImportText(value: String) = input.update { it.copy(importText = value) }

    fun clearExport() = input.update { it.copy(exported = null) }

    fun saveCurrent() = viewModelScope.launch {
        val presetId = settings.settings.first().defaultPreset
        val name = input.value.name.ifBlank { defaultName() }
        presets.save(
            CustomPreset(
                name = name,
                image = Presets.image(presetId),
                video = Presets.video(presetId),
                createdAt = System.currentTimeMillis(),
            ),
        )
        input.update { it.copy(name = "", failed = false) }
    }

    fun delete(id: Long) = viewModelScope.launch { presets.delete(id) }

    fun export() = viewModelScope.launch {
        val json = runCatching { presets.exportJson() }.getOrNull()
        input.update { it.copy(exported = json, failed = json == null) }
    }

    fun import() = viewModelScope.launch {
        val count = runCatching { presets.importJson(input.value.importText) }.getOrDefault(0)
        input.update { it.copy(importText = "", imported = count, failed = count == 0) }
    }

    private fun defaultName(): String = "Preset ${System.currentTimeMillis() % 10_000}"

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    PresetViewModel(MediaGraph.presets, MediaGraph.settings)
                }
            }
        }
    }
}
