package ir.kuchik.feature.image

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.core.model.Corner
import ir.kuchik.core.model.ExifPolicy
import ir.kuchik.core.model.Format
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.core.model.Reason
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
import ir.kuchik.design.rememberFormatters
import ir.kuchik.design.rememberNotificationPermission
import ir.kuchik.design.sharedKey
import kotlin.math.roundToInt

@Composable
fun ImageScreen(uri: String, onBack: () -> Unit, onDone: (String) -> Unit = {}) {
    if (uri.isBlank()) {
        Box(
            modifier = Modifier.fillMaxSize().statusBarsPadding().padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            EmptyState(
                title = stringResource(R.string.image_missing_title),
                body = stringResource(R.string.image_missing_body),
                actionLabel = stringResource(R.string.image_back),
                onAction = onBack,
            )
        }
        return
    }
    val context = LocalContext.current
    val hPad = screenPadding()
    // A fixed 320dp preview eats a small phone whole and leaves a tablet empty.
    // Take a share of the window instead, with sane bounds for landscape and foldables.
    val previewHeight = (LocalConfiguration.current.screenHeightDp.dp * 0.40f).coerceIn(160.dp, 420.dp)
    val viewModel: ImageViewModel = viewModel(factory = ImageViewModel.factory(context, uri))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val presetLabels = Presets.primary.associateWith { stringResource(presetLabel(it)) }
    val noCap = stringResource(R.string.image_target_none)
    val askNotifications = rememberNotificationPermission()
    val info = state.info
    val formatters = rememberFormatters()

    LaunchedEffect(state.resultIds) {
        val ids = state.resultIds ?: return@LaunchedEffect
        onDone(ids)
        viewModel.onIntent(ImageViewModel.Intent.Consumed)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        KuchikHeader(title = stringResource(R.string.image_title), onBack = onBack)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(previewHeight)
                .clip(RoundedCornerShape(28.dp))
                .sharedKey(PREVIEW_KEY),
        ) {
            CompareCanvas(
                before = state.before,
                after = state.after,
                modifier = Modifier.fillMaxSize(),
            )
        }

        BadgeRow(
            Badge(label = stringResource(R.string.image_original), value = formatters.bytes(info?.bytes ?: 0L)),
            Badge(label = stringResource(R.string.image_estimate), value = state.estimate?.let(formatters::bytes) ?: "—", accent = true),
            Badge(label = stringResource(R.string.image_dimensions), value = info?.let { formatters.digits("${it.width}×${it.height}") } ?: "—"),
        )

        SegmentedChoice(
            options = Presets.primary,
            selected = state.preset,
            onSelect = { viewModel.onIntent(ImageViewModel.Intent.Preset(it)) },
            label = { presetLabels.getValue(it) },
        )

        Text(text = stringResource(R.string.image_target), style = MaterialTheme.typography.titleMedium)
        SegmentedChoice(
            options = TARGETS,
            selected = state.targetBytes,
            onSelect = { viewModel.onIntent(ImageViewModel.Intent.TargetBytes(it)) },
            label = { target -> if (target == null) noCap else targetLabel(target, formatters) },
        )
        if (viewModel.willKeepOriginal()) {
            Text(
                text = stringResource(R.string.image_no_gain),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = stringResource(R.string.image_quality, formatters.count(state.quality)),
            style = MaterialTheme.typography.titleMedium,
        )
        PillSlider(
            value = state.quality.toFloat(),
            onValueChange = { viewModel.onIntent(ImageViewModel.Intent.Quality(it.roundToInt())) },
            // Never below the quality floor: below ~55 faces and Persian text
            // show blocking, so we shrink pixels instead (P0-6).
            valueRange = 55f..100f,
            steps = 44,
            contentDescription = stringResource(R.string.image_quality_label),
            label = { formatters.count(it.roundToInt()) },
        )
        if (state.pro) {
            val formatLabels = FORMATS.associateWith { stringResource(formatLabel(it)) }
            val exifLabels = EXIF_POLICIES.associateWith { stringResource(exifLabel(it)) }
            val cornerLabels = CORNERS.associateWith { stringResource(cornerLabel(it)) }
            Text(text = stringResource(R.string.image_format), style = MaterialTheme.typography.titleMedium)
            SegmentedChoice(
                options = FORMATS,
                selected = state.format,
                onSelect = { viewModel.onIntent(ImageViewModel.Intent.Format(it)) },
                label = { formatLabels.getValue(it) },
            )
            Text(text = stringResource(R.string.image_exif), style = MaterialTheme.typography.titleMedium)
            SegmentedChoice(
                options = EXIF_POLICIES,
                selected = state.exif,
                onSelect = { viewModel.onIntent(ImageViewModel.Intent.Exif(it)) },
                label = { exifLabels.getValue(it) },
            )
            Text(text = stringResource(R.string.image_watermark), style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = state.watermark,
                onValueChange = { viewModel.onIntent(ImageViewModel.Intent.Watermark(it)) },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.image_watermark_hint)) },
                modifier = Modifier.fillMaxWidth(),
            )
            SegmentedChoice(
                options = CORNERS,
                selected = state.corner,
                onSelect = { viewModel.onIntent(ImageViewModel.Intent.Placement(it)) },
                label = { cornerLabels.getValue(it) },
            )
        }
        if (state.estimating) {
            Text(
                text = stringResource(R.string.image_estimating),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        val error = state.error
        if (error != null) {
            ErrorNote(
                message = stringResource(
                    if (error == Reason.CORRUPT_FILE) R.string.image_error_corrupt else R.string.image_error,
                ),
            )
        }

        PrimaryAction(
            text = stringResource(R.string.image_compress),
            onClick = {
                askNotifications()
                viewModel.onIntent(ImageViewModel.Intent.Compress)
            },
            enabled = !state.busy && state.before != null,
        )
    }
}

@StringRes
private fun formatLabel(format: ImgFormat): Int = when (format) {
    ImgFormat.JPEG -> R.string.format_jpeg
    ImgFormat.WEBP_LOSSLESS -> R.string.format_webp_lossless
    ImgFormat.PNG -> R.string.format_png
    ImgFormat.HEIC -> R.string.format_heic
    else -> R.string.format_webp
}

@StringRes
private fun exifLabel(policy: ExifPolicy): Int = when (policy) {
    ExifPolicy.KEEP_ALL -> R.string.exif_keep
    ExifPolicy.STRIP_ALL -> R.string.exif_strip_all
    else -> R.string.exif_strip_gps
}

@StringRes
private fun cornerLabel(corner: Corner): Int = when (corner) {
    Corner.TOP_START -> R.string.corner_top_start
    Corner.TOP_END -> R.string.corner_top_end
    Corner.BOTTOM_START -> R.string.corner_bottom_start
    Corner.BOTTOM_END -> R.string.corner_bottom_end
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

private val TARGETS = listOf<Long?>(null, 300_000L, 500_000L, 1_000_000L, 2_000_000L)

private fun targetLabel(bytes: Long, formatters: ir.kuchik.design.Formatters): String =
    if (bytes >= 1_000_000L) {
        formatters.digits("${bytes / 1_000_000} MB")
    } else {
        formatters.digits("${bytes / 1_000} KB")
    }

private val FORMATS = listOf(ImgFormat.JPEG, ImgFormat.WEBP_LOSSY, ImgFormat.WEBP_LOSSLESS, ImgFormat.PNG)
private val EXIF_POLICIES = listOf(ExifPolicy.STRIP_GPS, ExifPolicy.STRIP_ALL, ExifPolicy.KEEP_ALL)
private val CORNERS = listOf(Corner.BOTTOM_END, Corner.BOTTOM_START, Corner.TOP_END, Corner.TOP_START)

private const val PREVIEW_KEY = "image-preview"
