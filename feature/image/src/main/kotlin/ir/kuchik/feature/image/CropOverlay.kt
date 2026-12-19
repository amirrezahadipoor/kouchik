package ir.kuchik.feature.image

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import ir.kuchik.core.model.CropRatio
import ir.kuchik.design.Motion
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

private const val MIN_SIZE = 0.12f
private const val HANDLE_TOUCH = 48f

private enum class Corner { TopLeft, TopRight, BottomLeft, BottomRight }

@Composable
fun CropOverlay(
    crop: Rect,
    ratio: CropRatio,
    onCropChange: (Rect) -> Unit,
    modifier: Modifier = Modifier,
    accent: Color = Color.White,
) {
    var viewport by remember { mutableStateOf(Size.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val settle = remember { Animatable(crop, Rect.VectorConverter) }
    LaunchedEffect(crop, dragging) {
        if (dragging) {
            settle.snapTo(crop)
            return@LaunchedEffect
        }
        if (settle.value != crop) {
            settle.animateTo(crop, Motion.spatialDefaultRect) { onCropChange(value) }
        }
    }
    val areaLabel = stringResource(R.string.crop_area)
    val handleLabel = stringResource(R.string.crop_handle)

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { viewport = Size(it.width.toFloat(), it.height.toFloat()) }
            .semantics { contentDescription = areaLabel },
    ) {
        Canvas(Modifier.fillMaxSize()) { drawScrim(crop, accent) }
        Corner.entries.forEach { corner ->
            CropHandle(
                corner = corner,
                crop = crop,
                ratio = ratio,
                viewport = viewport,
                label = handleLabel,
                accent = accent,
                onDraggingChange = { dragging = it },
                onCropChange = onCropChange,
            )
        }
    }
}

@Composable
private fun CropHandle(
    corner: Corner,
    crop: Rect,
    ratio: CropRatio,
    viewport: Size,
    label: String,
    accent: Color,
    onDraggingChange: (Boolean) -> Unit,
    onCropChange: (Rect) -> Unit,
) {
    val x = if (corner == Corner.TopLeft || corner == Corner.BottomLeft) crop.left else crop.right
    val y = if (corner == Corner.TopLeft || corner == Corner.TopRight) crop.top else crop.bottom
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (x * viewport.width - (HANDLE_TOUCH / 2f) * density).roundToInt(),
                    (y * viewport.height - (HANDLE_TOUCH / 2f) * density).roundToInt(),
                )
            }
            .size(HANDLE_TOUCH.dp)
            .pointerInput(crop, ratio, viewport) {
                if (viewport.width <= 0f || viewport.height <= 0f) return@pointerInput
                detectDragGestures(
                    onDragStart = { onDraggingChange(true) },
                    onDragEnd = { onDraggingChange(false) },
                    onDragCancel = { onDraggingChange(false) },
                ) { change, drag ->
                    change.consume()
                    onCropChange(
                        resize(
                            crop = crop,
                            corner = corner,
                            dx = drag.x / viewport.width,
                            dy = drag.y / viewport.height,
                            ratio = ratio,
                        ),
                    )
                }
            }
            .semantics { contentDescription = label },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val arm = 12.dp.toPx()
            val thickness = 4.dp.toPx()
            val sx = if (corner == Corner.TopLeft || corner == Corner.BottomLeft) -1f else 1f
            val sy = if (corner == Corner.TopLeft || corner == Corner.TopRight) -1f else 1f
            drawLine(accent, center, center + Offset(arm * sx, 0f), thickness, StrokeCap.Round)
            drawLine(accent, center, center + Offset(0f, arm * sy), thickness, StrokeCap.Round)
        }
    }
}

private fun DrawScope.drawScrim(crop: Rect, accent: Color) {
    val rect = Rect(
        crop.left * size.width,
        crop.top * size.height,
        crop.right * size.width,
        crop.bottom * size.height,
    )
    val overlay = Path().apply {
        fillType = PathFillType.EvenOdd
        addRect(Rect(0f, 0f, size.width, size.height))
        addRect(rect)
    }
    drawPath(overlay, Color.Black.copy(alpha = 0.55f))
    drawRect(accent, rect.topLeft, rect.size, style = Stroke(width = 2.dp.toPx()))
    val thirdW = rect.width / 3f
    val thirdH = rect.height / 3f
    for (i in 1..2) {
        drawLine(
            color = accent.copy(alpha = 0.35f),
            start = Offset(rect.left + thirdW * i, rect.top),
            end = Offset(rect.left + thirdW * i, rect.bottom),
            strokeWidth = 1.dp.toPx(),
        )
        drawLine(
            color = accent.copy(alpha = 0.35f),
            start = Offset(rect.left, rect.top + thirdH * i),
            end = Offset(rect.right, rect.top + thirdH * i),
            strokeWidth = 1.dp.toPx(),
        )
    }
}

private fun resize(crop: Rect, corner: Corner, dx: Float, dy: Float, ratio: CropRatio): Rect {
    var left = crop.left
    var top = crop.top
    var right = crop.right
    var bottom = crop.bottom
    when (corner) {
        Corner.TopLeft -> {
            left = (left + dx).coerceIn(0f, right - MIN_SIZE)
            top = (top + dy).coerceIn(0f, bottom - MIN_SIZE)
        }

        Corner.TopRight -> {
            right = (right + dx).coerceIn(left + MIN_SIZE, 1f)
            top = (top + dy).coerceIn(0f, bottom - MIN_SIZE)
        }

        Corner.BottomLeft -> {
            left = (left + dx).coerceIn(0f, right - MIN_SIZE)
            bottom = (bottom + dy).coerceIn(top + MIN_SIZE, 1f)
        }

        Corner.BottomRight -> {
            right = (right + dx).coerceIn(left + MIN_SIZE, 1f)
            bottom = (bottom + dy).coerceIn(top + MIN_SIZE, 1f)
        }
    }
    val locked = ratio.value
    if (locked != null) {
        val height = (right - left) / locked
        if (abs(height - (bottom - top)) > 0.001f) {
            when (corner) {
                Corner.TopLeft, Corner.TopRight -> top = max(0f, bottom - height)
                Corner.BottomLeft, Corner.BottomRight -> bottom = minOf(1f, top + height)
            }
        }
    }
    return Rect(
        left.coerceIn(0f, 1f),
        top.coerceIn(0f, 1f),
        right.coerceIn(0f, 1f),
        bottom.coerceIn(0f, 1f),
    )
}
