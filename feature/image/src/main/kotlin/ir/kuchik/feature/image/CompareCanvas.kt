package ir.kuchik.feature.image

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

fun interface BitmapRegionSource {
    suspend fun load(normalized: Rect, targetWidth: Int): ImageBitmap?
}

@Composable
fun CompareCanvas(
    before: ImageBitmap?,
    after: ImageBitmap?,
    modifier: Modifier = Modifier,
    transform: TransformState = rememberTransformState(),
    regionSource: BitmapRegionSource? = null,
    initialSplit: Float = 0.5f,
) {
    var split by remember { mutableFloatStateOf(initialSplit) }
    var viewport by remember { mutableStateOf(Size.Zero) }
    var tile by remember { mutableStateOf<ImageBitmap?>(null) }
    var tileRect by remember { mutableStateOf(Rect.Zero) }
    val dividerColor = MaterialTheme.colorScheme.onSurface
    val handleLabel = stringResource(R.string.compare_handle)

    val visible = if (transform.isPixelLevel && viewport != Size.Zero) {
        val spanX = 1f / transform.scale
        val spanY = 1f / transform.scale
        val cx = 0.5f - transform.offset.x / (viewport.width * transform.scale)
        val cy = 0.5f - transform.offset.y / (viewport.height * transform.scale)
        Rect(
            (cx - spanX / 2f).coerceIn(0f, 1f),
            (cy - spanY / 2f).coerceIn(0f, 1f),
            (cx + spanX / 2f).coerceIn(0f, 1f),
            (cy + spanY / 2f).coerceIn(0f, 1f),
        )
    } else {
        null
    }

    LaunchedEffect(visible, regionSource) {
        val source = regionSource
        if (visible == null || source == null) {
            tile = null
            tileRect = Rect.Zero
            return@LaunchedEffect
        }
        val loaded = source.load(visible, 1024)
        if (loaded != null) {
            tile = loaded
            tileRect = visible
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(Color.Black)
            .onSizeChanged { viewport = Size(it.width.toFloat(), it.height.toFloat()) }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    if (viewport != Size.Zero) transform.onGesture(zoom, pan, viewport)
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val image = before
            if (image == null) return@Canvas
            val fit = fitRect(image, size)
            val right = after ?: image
            val splitX = size.width * split
            clipRect(0f, 0f, splitX, size.height) {
                withTransform({
                    translate(transform.offset.x, transform.offset.y)
                    scale(transform.scale, transform.scale, pivot = fit.center)
                }) {
                    val overlay = tile
                    if (overlay != null && tileRect != Rect.Zero) {
                        drawFit(overlay, mapped(fit, tileRect))
                    } else {
                        drawFit(image, fit)
                    }
                }
            }
            clipRect(splitX, 0f, size.width, size.height) {
                withTransform({
                    translate(transform.offset.x, transform.offset.y)
                    scale(transform.scale, transform.scale, pivot = fit.center)
                }) {
                    drawFit(right, fit)
                }
            }
            drawLine(
                color = dividerColor.copy(alpha = 0.9f),
                start = Offset(splitX, 0f),
                end = Offset(splitX, size.height),
                strokeWidth = 2.dp.toPx(),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxHeight()
                .width(48.dp)
                .graphicsLayer {
                    translationX = (viewport.width * split) - 24.dp.toPx()
                }
                .pointerInput(viewport) {
                    if (viewport.width <= 0f) return@pointerInput
                    detectDragGestures { change, _ ->
                        split = (change.position.x / viewport.width).coerceIn(0.04f, 0.96f)
                        change.consume()
                    }
                }
                .semantics {
                    contentDescription = handleLabel
                    progressBarRangeInfo = ProgressBarRangeInfo(split, 0f..1f)
                    setProgress { target ->
                        split = target.coerceIn(0.04f, 0.96f)
                        true
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .width(8.dp)
                    .fillMaxHeight()
                    .background(dividerColor.copy(alpha = 0.35f)),
            )
            Box(
                modifier = Modifier
                    .width(36.dp)
                    .fillMaxHeight(0.08f)
                    .clip(CircleShape)
                    .background(dividerColor),
            )
        }
    }
}

private fun fitRect(image: ImageBitmap, space: Size): Rect {
    val scale = minOf(space.width / image.width, space.height / image.height)
    val width = image.width * scale
    val height = image.height * scale
    val left = (space.width - width) / 2f
    val top = (space.height - height) / 2f
    return Rect(left, top, left + width, top + height)
}

private fun mapped(fit: Rect, normalized: Rect): Rect = Rect(
    fit.left + fit.width * normalized.left,
    fit.top + fit.height * normalized.top,
    fit.left + fit.width * normalized.right,
    fit.top + fit.height * normalized.bottom,
)

private fun DrawScope.drawFit(image: ImageBitmap, dst: Rect) {
    if (dst.width <= 0f || dst.height <= 0f) return
    drawImage(
        image = image,
        srcOffset = IntOffset.Zero,
        srcSize = IntSize(image.width, image.height),
        dstOffset = IntOffset(dst.left.roundToInt(), dst.top.roundToInt()),
        dstSize = IntSize(dst.width.roundToInt().coerceAtLeast(1), dst.height.roundToInt().coerceAtLeast(1)),
        filterQuality = FilterQuality.Medium,
    )
}
