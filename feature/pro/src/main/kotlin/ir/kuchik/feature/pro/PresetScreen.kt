package ir.kuchik.feature.pro

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.design.screenPadding
import ir.kuchik.design.components.EmptyState
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.PrimaryAction
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.components.SoftDivider
import ir.kuchik.design.rememberFormatters

@Composable
fun PresetScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hPad = screenPadding()
    val viewModel: PresetViewModel = viewModel(factory = PresetViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val input = state.input

    LaunchedEffect(input.exported) {
        val json = input.exported ?: return@LaunchedEffect
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(send, null))
        viewModel.clearExport()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KuchikHeader(title = stringResource(R.string.pro_presets_title), onBack = onBack)

        OutlinedTextField(
            value = input.name,
            onValueChange = viewModel::setName,
            singleLine = true,
            placeholder = { Text(stringResource(R.string.pro_preset_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
        PrimaryAction(
            text = stringResource(R.string.pro_preset_save),
            onClick = viewModel::saveCurrent,
        )

        if (state.presets.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.pro_preset_empty_title),
                body = stringResource(R.string.pro_preset_empty_body),
            )
        } else {
            state.presets.forEach { preset ->
                SoftCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = preset.name, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = listOfNotNull(
                                    preset.image?.let { "JPEG q${it.quality}" },
                                    preset.video?.let { "${it.height ?: 0}p" },
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { viewModel.delete(preset.id) }) {
                            Text(
                                text = stringResource(R.string.pro_preset_delete),
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        }

        SoftDivider()
        Text(text = stringResource(R.string.pro_preset_share), style = MaterialTheme.typography.titleMedium)
        PrimaryAction(text = stringResource(R.string.pro_preset_export), onClick = viewModel::export)
        OutlinedTextField(
            value = input.importText,
            onValueChange = viewModel::setImportText,
            placeholder = { Text(stringResource(R.string.pro_preset_import_hint)) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
        )
        PrimaryAction(text = stringResource(R.string.pro_preset_import), onClick = viewModel::import)
        if (input.imported > 0) {
            Text(
                text = stringResource(R.string.pro_preset_imported, rememberFormatters().count(input.imported)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (input.failed) {
            Text(
                text = stringResource(R.string.pro_preset_failed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
