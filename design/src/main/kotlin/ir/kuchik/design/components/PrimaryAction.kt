package ir.kuchik.design.components

import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.pressScale
import ir.kuchik.design.primaryButtonShape
import ir.kuchik.design.rememberKuchikRipple

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current
    val reduce = LocalReduceMotion.current
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = primaryButtonShape()
    val ripple = rememberKuchikRipple(colors.onPrimary.copy(alpha = 0.32f))
    val glow by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0.30f,
        targetValue = 0.66f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowAlpha",
    )

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .graphicsLayer {
                    alpha = if (enabled) (if (reduce) 0.34f else glow * 0.8f) else 0f
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        renderEffect = BlurEffect(34f, 34f, TileMode.Decal)
                    }
                }
                .background(
                    brush = Brush.radialGradient(
                        colors = listOf(accents.glow, Color.Transparent),
                    ),
                    shape = shape,
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .pressScale(interaction)
                .clip(shape)
                .background(
                    brush = if (enabled) {
                        Brush.linearGradient(
                            listOf(colors.primary, accents.glow, colors.primary),
                        )
                    } else {
                        Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                    },
                )
                .border(1.dp, if (enabled) accents.hairline else Color.Transparent, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = ripple,
                    enabled = enabled,
                ) {
                    haptics.press()
                    onClick()
                }
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Box(Modifier.padding(end = 12.dp))
            }
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
                letterSpacing = 0.2.sp,
            )
        }
    }
}
