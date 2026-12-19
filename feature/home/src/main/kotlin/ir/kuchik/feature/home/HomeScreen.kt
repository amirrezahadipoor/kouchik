package ir.kuchik.feature.home

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import ir.kuchik.core.model.Format
import ir.kuchik.core.model.PresetId
import ir.kuchik.core.model.Presets
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.Motion
import ir.kuchik.design.screenPadding
import ir.kuchik.design.AuroraBackground
import ir.kuchik.design.PickKind
import ir.kuchik.design.components.ProgressWave
import ir.kuchik.design.components.SectionTitle
import ir.kuchik.design.components.SegmentedChoice
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.isWideWindow
import ir.kuchik.design.rememberFormatters
import ir.kuchik.design.AdaptiveRow
import ir.kuchik.design.rememberMediaPicker
import ir.kuchik.design.rememberNotificationPermission
import ir.kuchik.design.sharedKey
import ir.kuchik.design.tapTarget

@Composable
fun HomeScreen(
    onOpenResult: (String) -> Unit,
    onOpenImage: (String) -> Unit = {},
    onOpenVideo: (String) -> Unit = {},
    onOpenTools: () -> Unit = {},
    onOpenPresets: () -> Unit = {},
    onOpenDashboard: () -> Unit = {},
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    sharedUris: List<Uri> = emptyList(),
    onSharedConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val viewModel: HomeViewModel = viewModel(factory = HomeViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val askNotifications = rememberNotificationPermission()
    val pickImages = rememberMediaPicker(PickKind.IMAGES, multiple = true) {
        askNotifications()
        viewModel.onIntent(HomeViewModel.Intent.Images(it))
    }
    val pickVideos = rememberMediaPicker(PickKind.VIDEOS, multiple = true) {
        askNotifications()
        viewModel.onIntent(HomeViewModel.Intent.Videos(it))
    }

    LaunchedEffect(state.resultIds) {
        val ids = state.resultIds ?: return@LaunchedEffect
        onOpenResult(ids)
        viewModel.onIntent(HomeViewModel.Intent.Consumed)
    }
    LaunchedEffect(state.singleImage) {
        val single = state.singleImage ?: return@LaunchedEffect
        onOpenImage(single)
        viewModel.onIntent(HomeViewModel.Intent.Consumed)
    }
    LaunchedEffect(state.singleVideo) {
        val single = state.singleVideo ?: return@LaunchedEffect
        onOpenVideo(single)
        viewModel.onIntent(HomeViewModel.Intent.Consumed)
    }
    LaunchedEffect(sharedUris) {
        if (sharedUris.isEmpty()) return@LaunchedEffect
        askNotifications()
        viewModel.onIntent(HomeViewModel.Intent.Shared(sharedUris))
        onSharedConsumed()
    }

    when (state.onboarding) {
        null -> Unit
        true -> Onboarding(onDone = { viewModel.onIntent(HomeViewModel.Intent.FinishOnboarding) })
        false -> HomeContent(
            state = state,
            onPickImages = pickImages,
            onPickVideos = pickVideos,
            onOpenQueue = onOpenQueue,
            onOpenSettings = onOpenSettings,
            onOpenTools = onOpenTools,
            onOpenPresets = onOpenPresets,
            onOpenDashboard = onOpenDashboard,
            onPreset = { viewModel.onIntent(HomeViewModel.Intent.Preset(it)) },
        )
    }
}

@Composable
private fun HomeContent(
    state: HomeViewModel.UiState,
    onPickImages: () -> Unit,
    onPickVideos: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTools: () -> Unit,
    onOpenPresets: () -> Unit,
    onOpenDashboard: () -> Unit,
    onPreset: (String) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val formatters = rememberFormatters()
    val hPad = screenPadding()
    val wide = isWideWindow()
    val presetLabels = Presets.primary.associateWith { stringResource(presetLabel(it)) }
    AuroraBackground(topColor = colors.surface, bottomColor = colors.primaryContainer) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = hPad, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.home_app_name),
                    style = MaterialTheme.typography.displaySmall,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onOpenSettings, modifier = Modifier.tapTarget()) {
                    Text(text = stringResource(R.string.home_settings))
                }
            }

            SoftCard(modifier = Modifier.sharedKey(SAVED_KEY), onClick = onOpenQueue, sheen = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.home_saved_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.onSurfaceVariant,
                )
                val reduceMotion = LocalReduceMotion.current
                val saved by animateFloatAsState(
                    targetValue = state.savedBytes.toFloat(),
                    animationSpec = if (reduceMotion) snap() else Motion.countUp,
                    label = "savedCount",
                )
                Text(
                    text = formatters.bytes(saved.toLong()),
                    style = MaterialTheme.typography.displaySmall,
                )
                when {
                    state.activeJobs > 0 -> Column {
                        Text(
                            text = stringResource(
                                R.string.home_active_jobs,
                                formatters.count(state.activeJobs),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.primary,
                        )
                        // The same progress the result screen shows, so the app
                        // never tells two different stories at once.
                        Box(Modifier.padding(top = 10.dp)) {
                            ProgressWave(
                                progress = state.progress,
                                indeterminate = !state.measurable,
                                height = 12.dp,
                            )
                        }
                    }

                    state.savedBytes == 0L -> Text(
                        text = stringResource(R.string.home_empty_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )

                    else -> Text(
                        text = stringResource(R.string.home_queue_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
                    }
                    KuchikCompanion(
                        mood = when {
                            state.activeJobs > 0 -> CompanionMood.Working
                            state.savedBytes == 0L -> CompanionMood.Curious
                            else -> CompanionMood.Happy
                        },
                        size = 78.dp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }

            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ActionCard(
                        title = stringResource(R.string.home_images_title),
                        body = stringResource(R.string.home_images_body),
                        action = stringResource(R.string.home_pick),
                        onClick = onPickImages,
                        modifier = Modifier.weight(1f),
                    )
                    ActionCard(
                        title = stringResource(R.string.home_videos_title),
                        body = stringResource(R.string.home_videos_body),
                        action = stringResource(R.string.home_pick),
                        onClick = onPickVideos,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                ActionCard(
                    title = stringResource(R.string.home_images_title),
                    body = stringResource(R.string.home_images_body),
                    action = stringResource(R.string.home_pick),
                    onClick = onPickImages,
                )
                ActionCard(
                    title = stringResource(R.string.home_videos_title),
                    body = stringResource(R.string.home_videos_body),
                    action = stringResource(R.string.home_pick),
                    onClick = onPickVideos,
                )
            }

            if (state.pro) {
                // Three cards fit on a Pixel and turn into slivers on a 320dp phone or at
                // 2x font scale; AdaptiveRow decides how many columns actually fit.
                AdaptiveRow(items = PRO_ENTRIES.toList(), minItemWidth = 104.dp, spacing = 12.dp) { entry, itemModifier ->
                    ProCard(
                        title = stringResource(entry.title),
                        onClick = when (entry) {
                            ProEntry.DASHBOARD -> onOpenDashboard
                            ProEntry.TOOLS -> onOpenTools
                            ProEntry.PRESETS -> onOpenPresets
                        },
                        modifier = itemModifier,
                    )
                }
            }
            SectionTitle(text = stringResource(R.string.home_preset_title))
            SegmentedChoice(
                options = Presets.primary,
                selected = state.preset,
                onSelect = onPreset,
                label = { presetLabels.getValue(it) },
            )
            Text(
                text = stringResource(R.string.home_preset_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
            )
            if (state.busy) {
                Text(
                    text = stringResource(R.string.home_reading),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.primary,
                )
            }
            if (state.skipped > 0) {
                Text(
                    text = stringResource(R.string.home_skipped, formatters.count(state.skipped)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.tertiary,
                )
            }
        }
    }
}

@Composable
private fun ActionCard(
    title: String,
    body: String,
    action: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SoftCard(modifier = modifier, onClick = onClick) {
        Text(text = title, style = MaterialTheme.typography.titleLarge)
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = action,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun ProCard(title: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    SoftCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@StringRes
internal fun presetLabel(id: String): Int = when (id) {
    PresetId.HIGH -> R.string.preset_high
    PresetId.SMALLEST -> R.string.preset_smallest
    PresetId.MESSENGER -> R.string.preset_messenger
    PresetId.EMAIL -> R.string.preset_email
    PresetId.WEB -> R.string.preset_web
    else -> R.string.preset_balanced
}

private const val SAVED_KEY = "saved-stat"

private enum class ProEntry(@StringRes val title: Int) {
    DASHBOARD(R.string.home_pro_dashboard),
    TOOLS(R.string.home_pro_tools),
    PRESETS(R.string.home_pro_presets),
}

private val PRO_ENTRIES = ProEntry.entries
