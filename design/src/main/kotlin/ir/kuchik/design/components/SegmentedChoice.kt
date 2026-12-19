package ir.kuchik.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.kuchik.design.KuchikShapes
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.Motion
import ir.kuchik.design.isFiniteDp
import ir.kuchik.design.selectedChipShape

/**
 * A single-control choice row that measures its own labels before laying them out.
 *
 * Four Persian presets — «نهایت فشرده‌سازی», «ایده‌آل», «کیفیت بالا» — fit on one line on a
 * 411dp phone, and turn into nine clipped characters each on a 320dp phone at 2× font
 * scale. So the labels are measured with the real text style, and the control folds into
 * two columns (or one) the moment they would no longer fit. Nothing is ever ellipsised
 * because of the device; the layout gives way instead.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> SegmentedChoice(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current
    val haptics = LocalHaptics.current
    val reduce = LocalReduceMotion.current
    val chipShape = selectedChipShape()
    val spec = if (reduce) null else Motion.colorDefault

    val style = MaterialTheme.typography.labelLarge
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = remember(options, style) { options.associateWith(label) }
    val widest = remember(labels, style) {
        with(density) {
            labels.values.maxOfOrNull { text ->
                measurer.measure(AnnotatedString(text), style = style, maxLines = 1)
                    .size.width.toDp()
            } ?: 0.dp
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .clip(KuchikShapes.large)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, accents.hairline, KuchikShapes.large)
            .padding(6.dp),
    ) {
        // 32dp of breathing room (16 per side in the selected state) + 2dp of slack.
        val needed = widest + 34.dp
        val perRow = when {
            !maxWidth.isFiniteDp() -> options.size
            else -> (maxWidth / needed).toInt().coerceIn(1, options.size)
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            options.chunked(perRow).forEach { chunk ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .selectableGroup(),
                ) {
                    chunk.forEach { option ->
                        segment(
                            option = option,
                            selected = selected,
                            onSelect = onSelect,
                            text = labels.getValue(option),
                            style = style,
                            chipShape = chipShape,
                            spec = spec,
                            reduce = reduce,
                            haptics = haptics,
                            colors = colors,
                            accents = accents,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(perRow - chunk.size) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun <T> segment(
    option: T,
    selected: T,
    onSelect: (T) -> Unit,
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    chipShape: androidx.compose.ui.graphics.Shape,
    spec: androidx.compose.animation.core.FiniteAnimationSpec<androidx.compose.ui.graphics.Color>?,
    reduce: Boolean,
    haptics: ir.kuchik.design.KuchikHaptics,
    colors: androidx.compose.material3.ColorScheme,
    accents: ir.kuchik.design.KuchikAccents,
    modifier: Modifier = Modifier,
) {
    val isSelected = option == selected
    val background by animateColorAsState(
        targetValue = if (isSelected) colors.primary else Color.Transparent,
        animationSpec = spec ?: snap(),
        label = "segBg",
    )
    val fill = if (isSelected) {
        Brush.linearGradient(listOf(colors.primary, accents.glow))
    } else {
        SolidColor(Color.Transparent)
    }
    val content by animateColorAsState(
        targetValue = if (isSelected) colors.onPrimary else colors.onSurfaceVariant,
        animationSpec = spec ?: snap(),
        label = "segFg",
    )
    val horizontal by animateDpAsState(
        targetValue = if (isSelected) 16.dp else 12.dp,
        animationSpec = if (reduce) snap() else Motion.spatialDefaultDp,
        label = "segPad",
    )
    Box(
        modifier = modifier
            .fillMaxHeight()
            .heightIn(min = 48.dp)
            .clip(if (isSelected) chipShape else RoundedCornerShape(16.dp))
            .background(fill)
            .selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = {
                    if (!isSelected) {
                        haptics.segment()
                        onSelect(option)
                    }
                },
            )
            .padding(horizontal = horizontal, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = style,
            color = content,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
