package ir.kuchik.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ir.kuchik.core.model.AppLanguage
import ir.kuchik.core.model.AppSettings
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsStore(private val context: Context) {

    private object Keys {
        val language = stringPreferencesKey("language")
        val theme = stringPreferencesKey("theme")
        val proMode = booleanPreferencesKey("pro_mode")
        val persianDigits = booleanPreferencesKey("persian_digits")
        val defaultPreset = stringPreferencesKey("default_preset")
        val dynamicColor = booleanPreferencesKey("dynamic_color")
        val onboarded = booleanPreferencesKey("onboarded")
        val watchEnabled = booleanPreferencesKey("watch_enabled")
        val watchSince = longPreferencesKey("watch_since")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map { p ->
            AppSettings(
                language = p[Keys.language]?.let { tag ->
                    AppLanguage.entries.firstOrNull { it.tag == tag }
                } ?: AppLanguage.SYSTEM,
                theme = p[Keys.theme]?.let { name ->
                    ThemeMode.entries.firstOrNull { it.name == name }
                } ?: ThemeMode.SYSTEM,
                proMode = p[Keys.proMode] ?: false,
                persianDigits = p[Keys.persianDigits] ?: true,
                defaultPreset = p[Keys.defaultPreset] ?: PresetId.BALANCED,
                dynamicColor = p[Keys.dynamicColor] ?: false,
                onboarded = p[Keys.onboarded] ?: false,
                watchEnabled = p[Keys.watchEnabled] ?: false,
                watchSince = p[Keys.watchSince] ?: 0L,
            )
        }

    suspend fun setLanguage(value: AppLanguage) = edit { it[Keys.language] = value.tag }

    suspend fun setTheme(value: ThemeMode) = edit { it[Keys.theme] = value.name }

    suspend fun setProMode(value: Boolean) = edit { it[Keys.proMode] = value }

    suspend fun setPersianDigits(value: Boolean) = edit { it[Keys.persianDigits] = value }

    suspend fun setDefaultPreset(value: String) = edit { it[Keys.defaultPreset] = value }

    suspend fun setDynamicColor(value: Boolean) = edit { it[Keys.dynamicColor] = value }

    suspend fun setOnboarded(value: Boolean) = edit { it[Keys.onboarded] = value }

    suspend fun setWatchEnabled(value: Boolean) = edit { it[Keys.watchEnabled] = value }

    suspend fun setWatchSince(value: Long) = edit { it[Keys.watchSince] = value }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.settingsStore.edit { block(it) }
    }
}
