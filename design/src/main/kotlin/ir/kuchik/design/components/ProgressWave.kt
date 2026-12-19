package ir.kuchik.design.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ir.kuchik.design.KuchikShapes
import ir.kuchik.design.LocalReduceMotion
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun ProgressWave(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 16.dp,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val reduce = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "wave")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wavePhase",
    )
    val clamped = progress.coerceIn(0f, 1f)

    androidx.compose.foundation.layout.Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(KuchikShapes.extraLarge)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), KuchikShapes.extraLarge)
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f) }
            .drawBehind {
                drawRoundRect(
                    color = trackColor,
                    size = size,
                    cornerRadius = CornerRadius(size.height / 2f),
                )
                val width = size.width * clamped
                if (width <= 0f) return@drawBehind
                val amplitude = size.height * 0.22f
                val offset = if (reduce) 0f else phase * 2f * PI.toFloat()
                clipPath(roundedPath(width)) {
                    drawWave(activeColor, amplitude, offset)
                }
            },
    )
}

private fun DrawScope.roundedPath(width: Float): Path = Path().apply {
    addRoundRect(
        androidx.compose.ui.geometry.RoundRect(
            left = 0f,
            top = 0f,
            right = width,
            bottom = size.height,
            radiusX = size.height / 2f,
            radiusY = size.height / 2f,
        ),
    )
}

private fun DrawScope.drawWave(color: Color, amplitude: Float, offset: Float) {
    val wavelength = 72f
    val mid = size.height / 2f
    val path = Path().apply {
        moveTo(0f, mid)
        var x = 0f
        while (x <= size.width) {
            val y = mid + sin((x / wavelength) * 2f * PI.toFloat() + offset) * amplitude
            lineTo(x, y)
            x += 6f
        }
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(path, color)
}
