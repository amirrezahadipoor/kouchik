package ir.kuchik.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.os.Build

private const val AURORA_AGSL = """
uniform float2 size;
uniform float t;
uniform float3 c1;
uniform float3 c2;

half4 main(float2 p) {
    float2 u = p / size;
    float w = sin(u.x * 3.0 + t) * 0.5 + 0.5;
    float v = cos(u.y * 2.5 - t * 0.7) * 0.5 + 0.5;
    float3 mixed = mix(c1, c2, w * v);
    float vignette = 1.0 - 0.45 * length(u - float2(0.5));
    return half4(half3(mixed * vignette), 1.0);
}
"""

private val TopColor = Color(0xFF1A1F47)
private val BottomColor = Color(0xFF5A39A6)

@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    topColor: Color = TopColor,
    bottomColor: Color = BottomColor,
    content: @Composable BoxScope.() -> Unit,
) {
    val reduce = LocalReduceMotion.current
    val transition = rememberInfiniteTransition(label = "aurora")
    val time by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "auroraTime",
    )
    val shader = remember(topColor, bottomColor) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RuntimeShader(AURORA_AGSL) else null
    }
    val paint = remember { Paint() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                val phase = if (reduce) 0f else time * 6.2831855f
                if (shader != null) {
                    shader.setFloatUniform("size", size.width, size.height)
                    shader.setFloatUniform("t", phase)
                    shader.setFloatUniform("c1", topColor.red, topColor.green, topColor.blue)
                    shader.setFloatUniform("c2", bottomColor.red, bottomColor.green, bottomColor.blue)
                    paint.shader = shader
                    drawIntoCanvas { canvas ->
                        canvas.nativeCanvas.drawRect(0f, 0f, size.width, size.height, paint)
                    }
                } else {
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(topColor, bottomColor),
                            start = Offset(0f, 0f),
                            end = Offset(size.width, size.height),
                        ),
                    )
                }
            },
        content = content,
    )
}
