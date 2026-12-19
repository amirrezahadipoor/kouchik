package ir.kuchik.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.core.model.AppLanguage
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.ThemeMode
import ir.kuchik.design.screenPadding
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.SegmentedChoice
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.components.SoftDivider

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hPad = screenPadding()
    val viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.factory(context))
    val settings by viewModel.state.collectAsStateWithLifecycle()
    val languageLabels = AppLanguage.entries.associateWith { stringResource(languageLabel(it)) }
    val themeLabels = ThemeMode.entries.associateWith { stringResource(themeLabel(it)) }
    val presetLabels = Presets.primary.associateWith { stringResource(presetLabel(it)) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KuchikHeader(title = stringResource(R.string.settings_title), onBack = onBack)

        SectionTitle(R.string.settings_language)
        SegmentedChoice(
            options = AppLanguage.entries,
            selected = settings.language,
            onSelect = { viewModel.onIntent(SettingsViewModel.Intent.Language(it)) },
            label = { languageLabels.getValue(it) },
        )

        SectionTitle(R.string.settings_theme)
        SegmentedChoice(
            options = ThemeMode.entries,
            selected = settings.theme,
            onSelect = { viewModel.onIntent(SettingsViewModel.Intent.Theme(it)) },
            label = { themeLabels.getValue(it) },
        )

        SoftCard {
            ToggleRow(
                title = stringResource(R.string.settings_dynamic_color),
                checked = settings.dynamicColor,
                onChange = { viewModel.onIntent(SettingsViewModel.Intent.DynamicColor(it)) },
            )
            SoftDivider()
            ToggleRow(
                title = stringResource(R.string.settings_persian_digits),
                checked = settings.persianDigits,
                onChange = { viewModel.onIntent(SettingsViewModel.Intent.PersianDigits(it)) },
            )
            SoftDivider()
            ToggleRow(
                title = stringResource(R.string.settings_pro_mode),
                body = stringResource(R.string.settings_pro_mode_body),
                checked = settings.proMode,
                onChange = { viewModel.onIntent(SettingsViewModel.Intent.ProMode(it)) },
            )
        }

        SectionTitle(R.string.settings_default_preset)
        SegmentedChoice(
            options = Presets.primary,
            selected = settings.defaultPreset,
            onSelect = { viewModel.onIntent(SettingsViewModel.Intent.Preset(it)) },
            label = { presetLabels.getValue(it) },
        )

        SoftCard {
            Text(
                text = stringResource(R.string.settings_privacy_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_privacy_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun SectionTitle(@StringRes id: Int) {
    Text(
        text = stringResource(id),
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    body: String? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (body != null) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@StringRes
private fun languageLabel(value: AppLanguage): Int = when (value) {
    AppLanguage.SYSTEM -> R.string.settings_language_system
    AppLanguage.PERSIAN -> R.string.settings_language_fa
    AppLanguage.ENGLISH -> R.string.settings_language_en
}

@StringRes
private fun themeLabel(value: ThemeMode): Int = when (value) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
    ThemeMode.AMOLED -> R.string.settings_theme_amoled
}

@StringRes
private fun presetLabel(id: String): Int = when (id) {
    PresetId.HIGH -> R.string.preset_high
    PresetId.SMALLEST -> R.string.preset_smallest
    PresetId.MESSENGER -> R.string.preset_messenger
    PresetId.EMAIL -> R.string.preset_email
    PresetId.WEB -> R.string.preset_web
    else -> R.string.preset_balanced
}
