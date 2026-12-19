package ir.kuchik.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ir.kuchik.design.KuchikShapes
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.pressScale
import ir.kuchik.design.rememberKuchikRipple

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    /**
     * A single pass of light across the surface when the card first appears.
     * One shot, transform-free, and disabled for reduced motion — it is the
     * hologram on a credit card, not a marquee.
     */
    sheen: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val ripple = rememberKuchikRipple(colors.primary.copy(alpha = 0.14f))
    val shape = KuchikShapes.large
    val reduce = LocalReduceMotion.current
    val shine = remember { Animatable(0f) }
    LaunchedEffect(sheen, reduce) {
        if (sheen && !reduce) {
            kotlinx.coroutines.delay(120)
            shine.animateTo(1f, tween(durationMillis = 1150, easing = LinearEasing))
        }
    }

    Column(
        modifier = modifier
            .then(if (onClick != null) Modifier.pressScale(interaction) else Modifier)
            .clip(shape)
            // A hairline over a paper-soft gradient reads as "premium" without heavy shadows.
            .background(accents.cardGradient)
            .border(1.dp, accents.hairline, shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interaction,
                        indication = ripple,
                    ) {
                        haptics.segment()
                        onClick()
                    }
                } else {
                    Modifier
                },
            )
            .drawWithContent {
                drawContent()
                val t = shine.value
                if (sheen && t > 0f && t < 1f) {
                    val band = size.width * 0.34f
                    val x = -band + (size.width + band * 2f) * t
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                Color.White.copy(alpha = if (accents.isDark) 0.07f else 0.32f),
                                Color.Transparent,
                            ),
                            start = Offset(x, 0f),
                            end = Offset(x + band, size.height * 0.6f),
                        ),
                    )
                }
            }
            .padding(contentPadding),
        content = content,
    )
}
