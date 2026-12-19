package ir.kuchik.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity

/**
 * The calm backdrop.
 *
 * It used to be a full-screen `RuntimeShader` that moved forever: on a 3 GB phone
 * that is a per-frame AGSL pass over the whole window for a background nobody
 * looks at, and an endlessly drifting purple wash reads cheap rather than premium.
 * Now it is one vertical gradient plus two very low-alpha blooms, drawn once. Two
 * colours, no animation, no GPU cost - and the content is what stands out.
 */
@Composable
fun AuroraBackground(
    modifier: Modifier = Modifier,
    topColor: Color = Color(0xFFFBF8F3),
    bottomColor: Color = Color(0xFFEFE8FA),
    content: @Composable BoxScope.() -> Unit,
) {
    val accents = LocalKuchikAccents.current
    val density = LocalDensity.current
    val bloom = remember(accents, density) { 1f }

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(topColor, bottomColor),
                    ),
                )
                // One warm bloom high up, one violet bloom low: enough to keep the
                // surface from looking like a flat rectangle, quiet enough to read
                // text on top of it.
                val gold = accents.gold.copy(alpha = if (accents.isDark) 0.10f else 0.07f)
                val violet = accents.glow.copy(alpha = if (accents.isDark) 0.14f else 0.10f)
                val radius = size.minDimension * 0.9f * bloom
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(gold, Color.Transparent),
                        center = Offset(size.width * 0.82f, size.height * 0.06f),
                        radius = radius,
                    ),
                    radius = radius,
                    center = Offset(size.width * 0.82f, size.height * 0.06f),
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(violet, Color.Transparent),
                        center = Offset(size.width * 0.12f, size.height * 0.92f),
                        radius = radius * 1.1f,
                    ),
                    radius = radius * 1.1f,
                    center = Offset(size.width * 0.12f, size.height * 0.92f),
                )
                // A hairline of light along the top edge gives the sheet an edge.
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(accents.hairline, Color.Transparent),
                    ),
                    topLeft = Offset.Zero,
                    size = Size(size.width, size.height * 0.12f),
                )
            },
        content = content,
    )
}
