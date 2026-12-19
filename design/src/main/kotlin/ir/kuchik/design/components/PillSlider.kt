package ir.kuchik.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.kuchik.design.KuchikShapes
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.Motion
import kotlin.math.roundToInt

@Composable
fun PillSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    contentDescription: String? = null,
    label: (Float) -> String = { it.roundToInt().toString() },
) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current
    val haptics = LocalHaptics.current
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
        androidx.compose.ui.unit.LayoutDirection.Rtl
    val reduce = LocalReduceMotion.current
    var widthPx by remember { mutableIntStateOf(0) }
    var lastSnap by remember { mutableIntStateOf(Int.MIN_VALUE) }
    val span = (valueRange.endInclusive - valueRange.start).takeIf { it > 0f } ?: 1f
    val fraction = ((value - valueRange.start) / span).coerceIn(0f, 1f)
    val animated by animateFloatAsState(
        targetValue = fraction,
        animationSpec = if (reduce) androidx.compose.animation.core.snap() else Motion.spatialFast,
        label = "pillFraction",
    )

    fun emit(px: Float) {
        if (widthPx <= 0) return
        val position = (px / widthPx).coerceIn(0f, 1f)
        val raw = if (rtl) 1f - position else position
        val stepped = if (steps > 0) {
            (raw * steps).roundToInt().toFloat() / steps
        } else {
            raw
        }
        val snapIndex = (stepped * 1000).roundToInt()
        if (snapIndex != lastSnap) {
            lastSnap = snapIndex
            haptics.tick()
        }
        onValueChange(valueRange.start + stepped * span)
    }

    // The pill must grow with the system font, otherwise the knob label clips at 2x.
    val fontScale = LocalDensity.current.fontScale
    val barHeight = (56.dp * fontScale.coerceIn(1f, 1.6f)).coerceAtLeast(64.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
            .onSizeChanged { widthPx = it.width }
            .clip(KuchikShapes.extraLarge)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, accents.hairline, KuchikShapes.extraLarge)
            .pointerInput(enabled, widthPx, steps, valueRange) {
                if (!enabled) return@pointerInput
                detectTapGestures { emit(it.x) }
            }
            .pointerInput(enabled, widthPx, steps, valueRange) {
                if (!enabled) return@pointerInput
                detectDragGestures(
                    onDragStart = { emit(it.x) },
                    onDrag = { change, _ -> emit(change.position.x) },
                )
            }
            .drawBehind {
                val filled = size.width * animated
                if (filled <= 0f) return@drawBehind
                val left = if (rtl) size.width - filled else 0f
                drawRoundRect(
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        listOf(colors.primary, accents.glow),
                        start = androidx.compose.ui.geometry.Offset.Zero,
                        end = androidx.compose.ui.geometry.Offset(size.width, size.height),
                    ),
                    topLeft = androidx.compose.ui.geometry.Offset(left, 0f),
                    size = androidx.compose.ui.geometry.Size(filled, size.height),
                    cornerRadius = CornerRadius(size.height / 2f),
                )
            }
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange, steps)
                setProgress { target ->
                    onValueChange(target.coerceIn(valueRange.start, valueRange.endInclusive))
                    true
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val thumb = barHeight - 20.dp
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val travel = (size.width - thumb.toPx()).coerceAtLeast(0f)
                    val offset = animated * travel
                    translationX = if (rtl) -offset else offset
                }
                .size(thumb)
                .clip(CircleShape)
                .background(if (enabled) colors.primary else colors.outlineVariant),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label(value),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
        }
    }
}
