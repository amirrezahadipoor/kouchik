package ir.kuchik.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.kuchik.design.components.ResultBadge

/**
 * Lays items out in as many equal columns as fit, and wraps to a new line when they
 * do not.
 *
 * This is the whole defence against the two things that break phone layouts in the
 * wild: a 4.7" screen (320dp) and a 2.0× system font scale. Three 8dp-gap cards that
 * look right on a 411dp Pixel become 78dp slivers on the former — text then clips or
 * overflows instead of reflowing. Here the columns are computed from the *measured*
 * width, and the last line is padded with invisible weight spacers so every card keeps
 * the same width as the row above it.
 */
@Composable
fun <T> AdaptiveRow(
    items: List<T>,
    minItemWidth: Dp,
    modifier: Modifier = Modifier,
    spacing: Dp = 8.dp,
    content: @Composable (T, Modifier) -> Unit,
) {
    if (items.isEmpty()) return
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val perRow = when {
            !maxWidth.isFiniteDp() -> items.size
            else -> (((maxWidth + spacing) / (minItemWidth + spacing)).toInt())
                .coerceIn(1, items.size)
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            items.chunked(perRow).forEach { chunk ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    chunk.forEach { item ->
                        content(item, Modifier.weight(1f).fillMaxHeight())
                    }
                    repeat(perRow - chunk.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** `Dp.Infinity` shows up inside scrollables; treat it as "no constraint". */
internal fun Dp.isFiniteDp(): Boolean = value.isFinite()

@Immutable
data class Badge(val label: String, val value: String, val accent: Boolean = false)

/**
 * A row of statistic badges that becomes two rows (or a column) instead of squeezing.
 */
@Composable
fun BadgeRow(
    vararg badges: Badge,
    modifier: Modifier = Modifier,
    minItemWidth: Dp = 94.dp,
) {
    AdaptiveRow(
        items = badges.toList(),
        minItemWidth = minItemWidth,
        modifier = modifier,
        spacing = 8.dp,
    ) { badge, itemModifier ->
        ResultBadge(
            label = badge.label,
            value = badge.value,
            accent = badge.accent,
            modifier = itemModifier,
        )
    }
}
