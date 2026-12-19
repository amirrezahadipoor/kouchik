package ir.kuchik.core.media

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.ui.geometry.Rect
import kotlin.math.max
import kotlin.math.roundToInt

object ImageTransforms {

    fun apply(
        src: Bitmap,
        crop: Rect?,
        rotation: Int,
        flipHorizontal: Boolean = false,
        maxSide: Int? = null,
    ): Bitmap {
        var current = cropAndFlip(src, crop, flipHorizontal)
        current = rotate(current, rotation)
        current = resize(current, maxSide)
        return current
    }

    fun cropAndFlip(src: Bitmap, crop: Rect?, flipHorizontal: Boolean): Bitmap {
        val rect = crop ?: Rect(0f, 0f, 1f, 1f)
        // Clamp first so a crop touching an edge can never produce a 0-px bitmap.
        val left = (rect.left.coerceIn(0f, 1f) * src.width).roundToInt()
            .coerceIn(0, (src.width - 1).coerceAtLeast(0))
        val top = (rect.top.coerceIn(0f, 1f) * src.height).roundToInt()
            .coerceIn(0, (src.height - 1).coerceAtLeast(0))
        val right = (rect.right.coerceIn(0f, 1f) * src.width).roundToInt()
            .coerceIn(left + 1, src.width)
        val bottom = (rect.bottom.coerceIn(0f, 1f) * src.height).roundToInt()
            .coerceIn(top + 1, src.height)
        val width = right - left
        val height = bottom - top
        var out = src
        if (left != 0 || top != 0 || width != src.width || height != src.height) {
            out = Bitmap.createBitmap(src, left, top, width, height)
        }
        if (flipHorizontal) {
            val matrix = Matrix().apply { postScale(-1f, 1f) }
            val flipped = Bitmap.createBitmap(out, 0, 0, out.width, out.height, matrix, true)
            if (flipped !== out) out.recycle()
            out = flipped
        }
        return out
    }

    fun rotate(src: Bitmap, rotation: Int): Bitmap {
        val angle = ((rotation % 360) + 360) % 360
        if (angle == 0) return src
        val matrix = Matrix().apply { postRotate(angle.toFloat()) }
        val rotated = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
        if (rotated !== src) src.recycle()
        return rotated
    }

    fun resize(src: Bitmap, maxSide: Int?): Bitmap {
        if (maxSide == null) return src
        val longSide = max(src.width, src.height)
        if (longSide <= maxSide) return src
        val scale = maxSide.toFloat() / longSide
        val width = (src.width * scale).roundToInt().coerceAtLeast(1)
        val height = (src.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = BitmapDecoder.scaleFiltered(src, width, height)
        if (scaled !== src) src.recycle()
        return scaled
    }

    fun scaleBy(src: Bitmap, factor: Float): Bitmap {
        val width = (src.width * factor).roundToInt().coerceAtLeast(1)
        val height = (src.height * factor).roundToInt().coerceAtLeast(1)
        val scaled = BitmapDecoder.scaleFiltered(src, width, height)
        if (scaled !== src) src.recycle()
        return scaled
    }

    fun outputSize(info: Pair<Int, Int>, crop: Rect?, maxSide: Int?, rotation: Int): Pair<Int, Int> {
        val rect = crop ?: Rect(0f, 0f, 1f, 1f)
        var width = ((rect.right - rect.left) * info.first).roundToInt().coerceAtLeast(1)
        var height = ((rect.bottom - rect.top) * info.second).roundToInt().coerceAtLeast(1)
        if (((rotation % 360) + 360) % 360 in setOf(90, 270)) {
            val swap = width
            width = height
            height = swap
        }
        if (maxSide != null) {
            val longSide = max(width, height)
            if (longSide > maxSide) {
                val scale = maxSide.toFloat() / longSide
                width = (width * scale).roundToInt().coerceAtLeast(1)
                height = (height * scale).roundToInt().coerceAtLeast(1)
            }
        }
        return width to height
    }
}
