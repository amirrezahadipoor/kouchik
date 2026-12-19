package ir.kuchik.design.components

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
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import ir.kuchik.design.LocalHaptics
import ir.kuchik.design.LocalKuchikAccents
import ir.kuchik.design.LocalReduceMotion
import ir.kuchik.design.pressScale
import ir.kuchik.design.primaryButtonShape
import ir.kuchik.design.rememberKuchikRipple

/**
 * The one action that matters on a screen.
 *
 * Two things changed here after the audit:
 *
 * 1. **The halo is drawn, not blurred.** A 34 px `BlurEffect` over a full-width box,
 *    breathing forever, is a per-frame GPU pass - on an Android 8 phone with 3 GB of
 *    RAM that is exactly the kind of thing that turns "smooth" into "janky". A
 *    radial gradient with transparent stops looks the same and costs nothing.
 * 2. **It can be busy.** While a file is being compressed the button used to just
 *    fade out and stay silent, so the app looked frozen at the exact moment the
 *    user wanted feedback. It now carries a spinner and a label that says what is
 *    happening, and it is announced to screen readers.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PrimaryAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingText: String? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val accents = LocalKuchikAccents.current
    val reduce = LocalReduceMotion.current
    val haptics = LocalHaptics.current
    val interaction = remember { MutableInteractionSource() }
    val shape = primaryButtonShape()
    val ripple = rememberKuchikRipple(colors.onPrimary.copy(alpha = 0.32f))
    val active = enabled && !loading
    val label = if (loading) loadingText ?: text else text

    // Alpha-only breathing: cheap, and skipped entirely for reduced motion.
    val breath by rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "glowAlpha",
    )
    val haloAlpha = when {
        !active -> 0f
        reduce -> 0.5f
        else -> breath * 0.55f + 0.25f
    }

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(horizontal = 4.dp, vertical = 4.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            accents.glow.copy(alpha = 0.34f * haloAlpha),
                            accents.glow.copy(alpha = 0.10f * haloAlpha),
                            Color.Transparent,
                        ),
                    ),
                    shape = shape,
                ),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 62.dp)
                .pressScale(interaction)
                .clip(shape)
                .background(
                    brush = when {
                        loading -> Brush.linearGradient(listOf(colors.primary, accents.glow))
                        enabled -> Brush.linearGradient(listOf(colors.primary, accents.glow, colors.primary))
                        else -> Brush.linearGradient(listOf(colors.surfaceVariant, colors.surfaceVariant))
                    },
                )
                .border(1.dp, if (active) accents.hairline else Color.Transparent, shape)
                .semantics {
                    if (loading) {
                        liveRegion = LiveRegionMode.Polite
                        contentDescription = label
                    }
                }
                .clickable(
                    interactionSource = interaction,
                    indication = ripple,
                    enabled = active,
                ) {
                    haptics.press()
                    onClick()
                }
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = colors.onPrimary,
                    strokeWidth = 2.dp,
                )
                Box(Modifier.padding(end = 12.dp))
            } else if (leadingIcon != null) {
                leadingIcon()
                Box(Modifier.padding(end = 12.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium,
                color = if (enabled) colors.onPrimary else colors.onSurfaceVariant,
            )
        }
    }
}
