package ir.kuchik.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DelegatingNode
import androidx.compose.ui.node.DrawModifierNode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.max

@Stable
class KuchikRipple(
    private val color: Color,
    private val durationMillis: Int = 420,
) : IndicationNodeFactory {

    override fun create(interactionSource: InteractionSource): DelegatableNode =
        RippleNode(interactionSource, color, durationMillis)

    override fun equals(other: Any?): Boolean =
        other is KuchikRipple && other.color == color && other.durationMillis == durationMillis

    override fun hashCode(): Int = 31 * color.hashCode() + durationMillis
}

@Composable
fun rememberKuchikRipple(color: Color): KuchikRipple = remember(color) { KuchikRipple(color) }

private class RippleNode(
    private val interactionSource: InteractionSource,
    private val color: Color,
    private val durationMillis: Int,
) : DelegatingNode(), DrawModifierNode {

    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private val progress = Animatable(0f)
    private val strength = Animatable(0f)
    private var origin by mutableStateOf(Offset.Zero)

    init {
        scope.launch {
            interactionSource.interactions.collect { interaction ->
                when (interaction) {
                    is PressInteraction.Press -> {
                        origin = interaction.pressPosition
                        launch {
                            progress.snapTo(0f)
                            strength.snapTo(0.22f)
                            progress.animateTo(1f, tween(durationMillis))
                        }
                    }

                    is PressInteraction.Release, is PressInteraction.Cancel -> {
                        launch { strength.animateTo(0f, tween(180)) }
                    }
                }
            }
        }
    }

    override fun onDetach() {
        scope.cancel()
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val p = progress.value
        if (p <= 0f || p >= 1f) return
        val alpha = strength.value * (1f - p)
        if (alpha <= 0f) return
        clipRect(0f, 0f, size.width, size.height) {
            drawCircle(
                color = color.copy(alpha = color.alpha * alpha),
                radius = max(size.width, size.height) * (0.15f + p * 0.85f),
                center = origin,
            )
        }
    }
}
