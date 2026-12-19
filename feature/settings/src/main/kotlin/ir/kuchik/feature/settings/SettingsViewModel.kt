package ir.kuchik.feature.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ir.kuchik.core.data.MediaGraph
import ir.kuchik.core.data.SettingsStore
import ir.kuchik.core.model.AppLanguage
import ir.kuchik.core.model.AppSettings
import ir.kuchik.core.model.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val store: SettingsStore) : ViewModel() {

    sealed interface Intent {
        data class Language(val value: AppLanguage) : Intent
        data class Theme(val value: ThemeMode) : Intent
        data class ProMode(val value: Boolean) : Intent
        data class PersianDigits(val value: Boolean) : Intent
        data class DynamicColor(val value: Boolean) : Intent
        data class Preset(val id: String) : Intent
    }

    val state: StateFlow<AppSettings> = store.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    fun onIntent(intent: Intent) {
        viewModelScope.launch {
            when (intent) {
                is Intent.Language -> store.setLanguage(intent.value)
                is Intent.Theme -> store.setTheme(intent.value)
                is Intent.ProMode -> store.setProMode(intent.value)
                is Intent.PersianDigits -> store.setPersianDigits(intent.value)
                is Intent.DynamicColor -> store.setDynamicColor(intent.value)
                is Intent.Preset -> store.setDefaultPreset(intent.id)
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val app = context.applicationContext
            return viewModelFactory {
                initializer {
                    MediaGraph.ensure(app)
                    SettingsViewModel(MediaGraph.settings)
                }
            }
        }
    }
}
