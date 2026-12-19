package ir.kuchik.feature.pro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.design.screenPadding
import ir.kuchik.design.components.EmptyState
import ir.kuchik.design.Badge
import ir.kuchik.design.BadgeRow
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.ResultBadge
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.rememberFormatters

@Composable
fun DashboardScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val viewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val stats = state.stats
    val formatters = rememberFormatters()
    val hPad = screenPadding()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(hPad),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                KuchikHeader(title = stringResource(R.string.pro_dash_title), onBack = onBack)
                Text(
                    text = formatters.date(System.currentTimeMillis()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        }
        item {
            SoftCard(sheen = true) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pro_dash_saved),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = formatters.bytes(stats.savedBytes),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            letterSpacing = (-1).sp,
                        )
                        Text(
                            text = stringResource(R.string.pro_dash_percent, formatters.count(stats.percent)),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    KuchikCompanion(
                        mood = if (stats.count == 0) CompanionMood.Curious else CompanionMood.Happy,
                        progress = (stats.percent / 100f).takeIf { stats.count > 0 },
                        size = 74.dp,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                }
            }
        }
        item {
            BadgeRow(
                Badge(label = stringResource(R.string.pro_dash_files), value = formatters.count(stats.count)),
                Badge(label = stringResource(R.string.pro_dash_before), value = formatters.bytes(stats.beforeBytes)),
                Badge(label = stringResource(R.string.pro_dash_after), value = formatters.bytes(stats.afterBytes), accent = true),
            )
        }
        item {
            Text(
                text = stringResource(R.string.pro_dash_recent),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (state.recent.isEmpty()) {
            item {
                EmptyState(
                    title = stringResource(R.string.pro_dash_empty_title),
                    body = stringResource(R.string.pro_dash_empty_body),
                )
            }
        } else {
            items(
                items = state.recent,
                key = { it.id },
                contentType = { "recent" },
            ) { job -> RecentRow(job) }
        }
    }
}

@Composable
private fun RecentRow(job: Job) {
    val done = job.state as? JobState.Done ?: return
    val formatters = rememberFormatters()
    val hPad = screenPadding()
    SoftCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatters.digits("#${job.id}"),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "${formatters.bytes(done.before)} ← ${formatters.bytes(done.after)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.End,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(2f),
            )
            Text(
                text = formatters.percent(Format.savedPercent(done.before, done.after)),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.tertiary,
                letterSpacing = (-0.2).sp,
                modifier = Modifier.padding(start = 12.dp),
            )
        }
    }
}
