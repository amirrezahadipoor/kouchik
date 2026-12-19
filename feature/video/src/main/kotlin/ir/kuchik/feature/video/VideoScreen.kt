package ir.kuchik.feature.video

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.core.model.AudioMode
import ir.kuchik.core.model.Format
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.VidCodec
import ir.kuchik.design.screenPadding
import ir.kuchik.design.components.EmptyState
import ir.kuchik.design.components.ErrorNote
import ir.kuchik.design.Badge
import ir.kuchik.design.BadgeRow
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.PillSlider
import ir.kuchik.design.components.PrimaryAction
import ir.kuchik.design.components.ResultBadge
import ir.kuchik.design.components.SegmentedChoice
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.rememberFormatters
import ir.kuchik.design.rememberNotificationPermission
import kotlin.math.roundToInt

@Composable
fun VideoScreen(uri: String, onBack: () -> Unit, onDone: (String) -> Unit = {}) {
    if (uri.isBlank()) {
        Box(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = stringResource(R.string.video_missing_title),
                body = stringResource(R.string.video_missing_body),
                actionLabel = stringResource(R.string.video_back),
                onAction = onBack,
            )
        }
        return
    }
    val context = LocalContext.current
    val hPad = screenPadding()
    val viewModel: VideoViewModel = viewModel(factory = VideoViewModel.factory(context, uri))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val info = state.info
    val formatters = rememberFormatters()
    val codecLabels = VID_CODECS.associateWith { stringResource(codecLabel(it)) }
    val heightLabels = HEIGHTS.associateWith { formatters.digits("$it p") }
    val audioLabels = AUDIO_MODES.associateWith { stringResource(audioLabel(it)) }
    val askNotifications = rememberNotificationPermission()

    LaunchedEffect(state.resultIds) {
        val ids = state.resultIds ?: return@LaunchedEffect
        onDone(ids)
        viewModel.onIntent(VideoViewModel.Intent.Consumed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KuchikHeader(title = stringResource(R.string.video_title), onBack = onBack)

        BadgeRow(
            Badge(label = stringResource(R.string.video_size), value = formatters.bytes(info?.bytes ?: 0L)),
            Badge(label = stringResource(R.string.video_estimate), value = state.estimate?.let(formatters::bytes) ?: "—", accent = true),
            Badge(label = stringResource(R.string.video_duration), value = info?.let { formatters.duration(it.durationMs) } ?: "—"),
        )

        if (state.pro) {
            SectionTitle(R.string.video_codec)
            SegmentedChoice(
                options = VID_CODECS,
                selected = state.codec,
                onSelect = { viewModel.onIntent(VideoViewModel.Intent.Codec(it)) },
                label = { codecLabels.getValue(it) },
            )
            SectionTitle(R.string.video_resolution)
            SegmentedChoice(
                options = HEIGHTS,
                selected = state.height,
                onSelect = { viewModel.onIntent(VideoViewModel.Intent.Height(it)) },
                label = { heightLabels.getValue(it) },
            )
            SoftCard {
                Text(
                    text = stringResource(R.string.video_bitrate, formatters.count(state.kbps)),
                    style = MaterialTheme.typography.titleMedium,
                )
                PillSlider(
                    value = state.kbps.toFloat(),
                    onValueChange = { viewModel.onIntent(VideoViewModel.Intent.Bitrate(it.roundToInt())) },
                    valueRange = 600f..12_000f,
                    label = { formatters.digits("${(it / 1000f).roundToInt()} Mbps") },
                )
            }
            SectionTitle(R.string.video_audio)
            SegmentedChoice(
                options = AUDIO_MODES,
                selected = state.audio,
                onSelect = { viewModel.onIntent(VideoViewModel.Intent.Audio(it)) },
                label = { audioLabels.getValue(it) },
            )
            SoftCard {
                Text(
                    text = stringResource(R.string.video_speed, formatters.digits(state.speed.toString())),
                    style = MaterialTheme.typography.titleMedium,
                )
                PillSlider(
                    value = state.speed,
                    onValueChange = { viewModel.onIntent(VideoViewModel.Intent.Speed((it * 4).roundToInt() / 4f)) },
                    valueRange = 0.25f..2f,
                    label = { formatters.digits("×${(it * 100).roundToInt() / 100f}") },
                )
            }
        }

        if (info?.isHdr == true) {
            SoftCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.video_hdr),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(R.string.video_hdr_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.hdrToSdr,
                        onCheckedChange = { viewModel.onIntent(VideoViewModel.Intent.HdrToSdr(it)) },
                    )
                }
            }
        }

        val error = state.error
        if (error != null) {
            ErrorNote(
                message = stringResource(
                    if (error == Reason.CORRUPT_FILE) R.string.video_error_corrupt else R.string.video_error,
                ),
            )
        }

        PrimaryAction(
            text = stringResource(R.string.video_compress),
            onClick = {
                askNotifications()
                viewModel.onIntent(VideoViewModel.Intent.Compress)
            },
            enabled = !state.busy && info != null,
        )
    }
}

@Composable
private fun SectionTitle(@StringRes id: Int) {
    Text(text = stringResource(id), style = MaterialTheme.typography.titleMedium)
}

@StringRes
private fun codecLabel(codec: VidCodec): Int = when (codec) {
    VidCodec.HEVC -> R.string.video_codec_hevc
    VidCodec.AV1 -> R.string.video_codec_av1
    else -> R.string.video_codec_h264
}

@StringRes
private fun audioLabel(mode: AudioMode): Int = when (mode) {
    AudioMode.REMOVE -> R.string.video_audio_remove
    AudioMode.KEEP -> R.string.video_audio_keep
    AudioMode.AAC_64 -> R.string.video_audio_64
    AudioMode.AAC_96 -> R.string.video_audio_96
    AudioMode.AAC_128 -> R.string.video_audio_128
}

private val VID_CODECS = listOf(VidCodec.H264, VidCodec.HEVC)
private val HEIGHTS = listOf(480, 720, 1080)
private val AUDIO_MODES = listOf(AudioMode.KEEP, AudioMode.AAC_64, AudioMode.AAC_96, AudioMode.REMOVE)
