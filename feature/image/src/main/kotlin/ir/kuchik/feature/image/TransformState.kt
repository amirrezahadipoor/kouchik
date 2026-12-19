package ir.kuchik.feature.image

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

@Stable
class TransformState(
    initialScale: Float = 1f,
    val minScale: Float = 1f,
    val maxScale: Float = 8f,
) {
    var scale by mutableFloatStateOf(initialScale)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    val isZoomed: Boolean get() = scale > 1.02f
    val isPixelLevel: Boolean get() = scale >= 2.5f

    fun onGesture(zoom: Float, pan: Offset, viewport: Size) {
        val next = (scale * zoom).coerceIn(minScale, maxScale)
        val maxX = (viewport.width * (next - 1f) / 2f).coerceAtLeast(0f)
        val maxY = (viewport.height * (next - 1f) / 2f).coerceAtLeast(0f)
        scale = next
        offset = Offset(
            (offset.x + pan.x).coerceIn(-maxX, maxX),
            (offset.y + pan.y).coerceIn(-maxY, maxY),
        )
        if (next == minScale) offset = Offset.Zero
    }

    fun reset() {
        scale = minScale
        offset = Offset.Zero
    }
}

@Composable
fun rememberTransformState(): TransformState = remember { TransformState() }
