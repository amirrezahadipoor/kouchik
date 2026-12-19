package ir.kuchik.feature.queue

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.kuchik.core.data.messageRes
import ir.kuchik.core.data.suggestSafer
import ir.kuchik.core.model.Format
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.JobState
import ir.kuchik.core.model.Params
import ir.kuchik.design.screenPadding
import ir.kuchik.design.components.EmptyState
import ir.kuchik.design.components.KuchikHeader
import ir.kuchik.design.components.ErrorNote
import ir.kuchik.design.components.CompanionMood
import ir.kuchik.design.components.KuchikCompanion
import ir.kuchik.design.components.ProgressWave
import ir.kuchik.design.components.ResultBadge
import ir.kuchik.design.components.SoftCard
import ir.kuchik.design.rememberFormatters
import ir.kuchik.design.tapTarget

@Composable
fun QueueScreen(onBack: () -> Unit, onOpenSettings: () -> Unit = {}) {
    val context = LocalContext.current
    val viewModel: QueueViewModel = viewModel(factory = QueueViewModel.factory(context))
    val state by viewModel.state.collectAsStateWithLifecycle()
    val hPad = screenPadding()

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        KuchikHeader(
            title = stringResource(R.string.queue_title),
            onBack = onBack,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            trailing = {
                TextButton(onClick = onOpenSettings, modifier = Modifier.tapTarget()) {
                    Text(stringResource(R.string.queue_settings))
                }
            },
        )

        if (state.jobs.isEmpty()) {
            EmptyState(
                title = stringResource(R.string.queue_empty_title),
                body = stringResource(R.string.queue_empty_body),
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = hPad, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    items = state.jobs,
                    key = { it.id },
                    contentType = { it.state::class },
                ) { job ->
                    JobCard(
                        job = job,
                        live = state.live[job.id],
                        onRetry = viewModel::retry,
                        onCancel = viewModel::cancel,
                    )
                }
            }
        }
    }
}

@Composable
private fun JobCard(
    job: Job,
    live: Float?,
    onRetry: (Long) -> Unit,
    onCancel: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val formatters = rememberFormatters()
    SoftCard {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(
                    if (job.params is Params.Video) R.string.queue_video else R.string.queue_image,
                ),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = formatters.digits("#${job.id}"),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
        when (val current = job.state) {
            is JobState.Queued -> Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.queue_waiting),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { onCancel(job.id) }, modifier = Modifier.tapTarget()) {
                    Text(
                        text = stringResource(R.string.queue_cancel),
                        color = colors.error,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }

            is JobState.Running -> {
                val progress = (live ?: current.p).coerceIn(0f, 1f)
                // Before the encoder reports its first figure we show a moving
                // band: an empty 0 % bar at the start of a long video looks broken.
                ProgressWave(progress = progress, indeterminate = progress <= 0.01f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatters.percent((progress * 100).toInt()),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.tertiary,
                        modifier = Modifier.weight(1f),
                    )
                    KuchikCompanion(
                        mood = CompanionMood.Working,
                        progress = progress,
                        size = 52.dp,
                        interactive = false,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    TextButton(onClick = { onCancel(job.id) }) {
                        Text(
                            text = stringResource(R.string.queue_cancel),
                            color = colors.error,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            is JobState.Done -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ResultBadge(
                    label = stringResource(R.string.queue_before),
                    value = formatters.bytes(current.before),
                )
                ResultBadge(
                    label = stringResource(R.string.queue_after),
                    value = formatters.bytes(current.after),
                    accent = true,
                )
                ResultBadge(
                    label = stringResource(R.string.queue_saved),
                    value = formatters.percent(Format.savedPercent(current.before, current.after)),
                )
            }

            is JobState.Skipped -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ResultBadge(
                    label = stringResource(R.string.queue_kept),
                    value = formatters.bytes(current.bytes),
                )
                Text(
                    text = stringResource(current.reason.messageRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }

            is JobState.Failed -> ErrorNote(
                message = stringResource(current.reason.messageRes()),
                hint = if (current.reason.suggestSafer()) {
                    stringResource(R.string.queue_safer_hint)
                } else {
                    null
                },
                actionLabel = stringResource(R.string.queue_retry),
                onAction = { onRetry(job.id) },
            )
        }
    }
}
