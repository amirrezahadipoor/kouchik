package ir.kuchik.feature.pro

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
import ir.kuchik.design.screenPadding
import ir.kuchik.design.PickKind
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.ProgressWave
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.rememberMediaPicker

@Composable
fun ToolsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hPad = screenPadding()
    val viewModel: ToolsViewModel = viewModel(factory = ToolsViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val pickVideoForAudio = rememberMediaPicker(PickKind.VIDEOS, multiple = false) {
        it.firstOrNull()?.let(viewModel::extractAudio)
    }
    val pickVideoForGif = rememberMediaPicker(PickKind.VIDEOS, multiple = false) {
        it.firstOrNull()?.let(viewModel::makeGif)
    }
    val pickImages = rememberMediaPicker(PickKind.IMAGES, multiple = true) {
        if (it.isNotEmpty()) viewModel.makePdf(it)
    }
    val busy = state.running != null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        KuchikHeader(title = stringResource(R.string.pro_tools_title), onBack = onBack)

        ToolCard(
            title = stringResource(R.string.pro_tools_audio),
            body = stringResource(R.string.pro_tools_audio_body),
            action = stringResource(R.string.pro_tools_pick_video),
            enabled = !busy,
            onAction = pickVideoForAudio,
        )
        ToolCard(
            title = stringResource(R.string.pro_tools_gif),
            body = stringResource(R.string.pro_tools_gif_body),
            action = stringResource(R.string.pro_tools_pick_video),
            enabled = !busy,
            onAction = pickVideoForGif,
        )
        ToolCard(
            title = stringResource(R.string.pro_tools_pdf),
            body = stringResource(R.string.pro_tools_pdf_body),
            action = stringResource(R.string.pro_tools_pick_images),
            enabled = !busy,
            onAction = pickImages,
        )

        SoftCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.pro_tools_watch),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(R.string.pro_tools_watch_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.watchEnabled,
                    onCheckedChange = { viewModel.setWatch(it) },
                )
            }
        }

        if (state.running != null) {
            ProgressWave(progress = state.progress)
            Text(
                text = stringResource(
                    when (state.running) {
                        ToolsViewModel.Tool.AUDIO -> R.string.pro_tools_running_audio
                        ToolsViewModel.Tool.GIF -> R.string.pro_tools_running_gif
                        ToolsViewModel.Tool.PDF -> R.string.pro_tools_running_pdf
                        null -> R.string.pro_tools_running_audio
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        state.messageRes?.let { message ->
            val failed = message == R.string.pro_tools_failed
            Text(
                text = stringResource(message),
                style = MaterialTheme.typography.bodyMedium,
                color = if (failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun ToolCard(
    title: String,
    body: String,
    action: String,
    enabled: Boolean,
    onAction: () -> Unit,
) {
    SoftCard {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onAction, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
            Text(text = action, modifier = Modifier.fillMaxWidth())
        }
    }
}
