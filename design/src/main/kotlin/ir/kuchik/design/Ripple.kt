package ir.kuchik.design

import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.Indication

/**
 * The app's touch feedback.
 *
 * An earlier version hand-rolled this: a custom `IndicationNodeFactory` that drove an
 * `Animatable` from `CoroutineScope(Dispatchers.Main.immediate)`. That scope has no
 * `MonotonicFrameClock`, so the first frame of the press animation threw
 * `IllegalStateException: A MonotonicFrameClock is not available in this CoroutineContext`
 * — which means the app crashed on the very first tap, in every screen. The ten-pass
 * Robolectric gauntlet caught it; no static check could have.
 *
 * Material's own `ripple` is drawn from the node's frame clock, is disabled for
 * accessibility, and costs nothing extra, so the honest fix is to use it. The premium
 * feel is not lost: `Modifier.pressScale` adds the squeeze, and that one lives in
 * composition where a frame clock is guaranteed.
 */
@Composable
fun rememberKuchikRipple(
    color: Color,
    unbounded: Boolean = false,
): Indication = remember(color, unbounded) {
    ripple(color = color, bounded = !unbounded)
}
