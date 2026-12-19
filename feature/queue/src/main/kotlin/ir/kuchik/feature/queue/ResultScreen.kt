package ir.kuchik.feature.queue

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.core.model.Format
import ir.kuchik.design.screenPadding
import ir.kuchik.design.Motion
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.ErrorNote
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.PrimaryAction
import ir.kuchik.design.components.ProgressWave
import ir.kuchik.design.Badge
import ir.kuchik.design.BadgeRow
import ir.kuchik.design.components.ResultBadge
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.rememberFormatters
import ir.kuchik.design.sharedKey
import kotlin.math.roundToInt

@Composable
fun ResultScreen(jobIds: String, onDone: () -> Unit) {
    val context = LocalContext.current
    val hPad = screenPadding()
    val viewModel: ResultViewModel = viewModel(factory = ResultViewModel.factory(context, jobIds))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val summary = state.summary
    val formatters = rememberFormatters()

    val percent by animateFloatAsState(
        targetValue = Format.savedPercent(summary.beforeBytes, summary.afterBytes).toFloat(),
        animationSpec = Motion.countUp,
        label = "percent",
    )
    val before by animateFloatAsState(
        targetValue = summary.beforeBytes.toFloat(),
        animationSpec = Motion.countUp,
        label = "before",
    )
    val after by animateFloatAsState(
        targetValue = summary.afterBytes.toFloat(),
        animationSpec = Motion.countUp,
        label = "after",
    )
    val colors = MaterialTheme.colorScheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = hPad, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(R.string.result_title),
            style = MaterialTheme.typography.displaySmall,
        )
        SoftCard(modifier = Modifier.sharedKey("saved-stat"), sheen = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.result_saved),
                style = MaterialTheme.typography.labelLarge,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = formatters.percent(percent.roundToInt()),
                style = MaterialTheme.typography.displayMedium,
                color = colors.tertiary,
                letterSpacing = (-1.2).sp,
            )
            Text(
                text = stringResource(R.string.result_count, formatters.count(summary.count)),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
                }
                KuchikCompanion(
                    mood = if (summary.failures > 0) CompanionMood.Oops else CompanionMood.Happy,
                    progress = percent / 100f,
                    size = 84.dp,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            if (summary.failures > 0) {
                Text(
                    text = stringResource(R.string.result_failures, formatters.count(summary.failures)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.error,
                )
            }
        }
        BadgeRow(
            Badge(label = stringResource(R.string.result_before), value = formatters.bytes(before.toLong())),
            Badge(label = stringResource(R.string.result_after), value = formatters.bytes(after.toLong()), accent = true),
            Badge(label = stringResource(R.string.result_time), value = formatters.duration(summary.durationMs)),
        )
        if (summary.count == 0 && summary.failures > 0) {
            ErrorNote(
                message = stringResource(R.string.result_failures, formatters.count(summary.failures)),
                hint = stringResource(R.string.queue_safer_hint),
            )
        }
        if (state.running) {
            ProgressWave(progress = 0.5f)
            Text(
                text = stringResource(R.string.result_running),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
            )
        }
        PrimaryAction(text = stringResource(R.string.result_done), onClick = onDone)
    }
}
