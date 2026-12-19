package ir.kuchik.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlin.math.max
import kotlin.math.roundToInt

class BitmapDecoder(private val context: Context) {

    private val resolver get() = context.contentResolver

    fun bounds(uri: Uri): BitmapFactory.Options =
        BitmapFactory.Options().apply {
            inJustDecodeBounds = true
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, this) }
        }

    fun orientation(uri: Uri): Int = runCatching {
        resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }
    }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL

    fun decode(uri: Uri, maxSide: Int?): Bitmap {
        val bounds = bounds(uri)
        val width = bounds.outWidth
        val height = bounds.outHeight
        require(width > 0 && height > 0) { "unreadable image" }
        val megapixels = width.toLong() * height.toLong() / 1_000_000f
        val limit = maxSide ?: if (megapixels > 64f) 8192 else null

        var decoderAppliedExif = false
        val raw = when {
            megapixels > 64f -> decodeTiled(uri, width, height, limit ?: 8192)
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                // ImageDecoder bakes the EXIF rotation into the pixels.
                decoderAppliedExif = true
                decodeModern(uri, limit)
            }

            else -> decodeLegacy(uri, width, height, limit)
        }
        return if (decoderAppliedExif) raw else upright(raw, orientation(uri))
    }

    fun decodeRegion(uri: Uri, rect: Rect, sample: Int): Bitmap? {
        val decoder = resolver.openInputStream(uri)?.use {
            BitmapRegionDecoder.newInstance(it, false)
        } ?: return null
        return try {
            decoder.decodeRegion(rect, BitmapFactory.Options().apply {
                inSampleSize = sample.coerceAtLeast(1)
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } finally {
            decoder.recycle()
        }
    }

    fun decodeCenterSquare(uri: Uri, side: Int): Bitmap {
        val bounds = bounds(uri)
        val width = bounds.outWidth
        val height = bounds.outHeight
        if (width <= 0 || height <= 0) error("unreadable image")
        val small = minOf(width, height)
        if (small <= side * 2) return decode(uri, side)
        val left = (width - small) / 2
        val top = (height - small) / 2
        val rect = Rect(left, top, left + small, top + small)
        val sample = max(1, small / side)
        val region = decodeRegion(uri, rect, sample) ?: return decode(uri, side)
        return scaleFiltered(region, side, side)
    }

    private fun decodeModern(uri: Uri, maxSide: Int?): Bitmap {
        val source = ImageDecoder.createSource(resolver, uri)
        return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = false
            val width = info.size.width
            val height = info.size.height
            if (maxSide != null) {
                val longSide = max(width, height)
                if (longSide > maxSide) {
                    val scale = maxSide.toFloat() / longSide
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
            }
        }
    }

    private fun decodeLegacy(uri: Uri, width: Int, height: Int, maxSide: Int?): Bitmap {
        var sample = 1
        if (maxSide != null) {
            val longSide = max(width, height)
            while (longSide / (sample * 2) >= maxSide) sample *= 2
        }
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: error("unreadable image")
        return if (maxSide != null && max(decoded.width, decoded.height) > maxSide) {
            val scale = maxSide.toFloat() / max(decoded.width, decoded.height)
            scaleFiltered(
                decoded,
                (decoded.width * scale).roundToInt(),
                (decoded.height * scale).roundToInt(),
            )
        } else {
            decoded
        }
    }

    private fun decodeTiled(uri: Uri, width: Int, height: Int, maxSide: Int): Bitmap {
        val decoder = resolver.openInputStream(uri)?.use {
            BitmapRegionDecoder.newInstance(it, false)
        } ?: error("unreadable image")
        val sideScale = (maxSide.toFloat() / max(width, height)).coerceAtMost(1f)
        // Keep the ARGB_8888 result under the pixel budget so huge panoramas cannot OOM.
        val areaScale = (MAX_PIXELS.toDouble() / (width.toDouble() * height)).toFloat()
            .coerceAtMost(1f)
        val scale = minOf(sideScale, areaScale).coerceAtLeast(0.01f)
        val outW = (width * scale).roundToInt().coerceAtLeast(1)
        val outH = (height * scale).roundToInt().coerceAtLeast(1)
        val output = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val tile = 2048
        try {
            var top = 0
            while (top < height) {
                var left = 0
                while (left < width) {
                    val right = minOf(left + tile, width)
                    val bottom = minOf(top + tile, height)
                    val sample = max(1, (1f / scale).toInt())
                    val piece = decoder.decodeRegion(
                        Rect(left, top, right, bottom),
                        BitmapFactory.Options().apply {
                            inSampleSize = sample
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    )
                    val dst = Rect(
                        (left * scale).roundToInt(),
                        (top * scale).roundToInt(),
                        (right * scale).roundToInt(),
                        (bottom * scale).roundToInt(),
                    )
                    canvas.drawBitmap(piece, null, dst, paint)
                    piece.recycle()
                    left = right
                }
                top += tile
            }
        } finally {
            decoder.recycle()
        }
        return output
    }

    private fun upright(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }

            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }

            else -> return bitmap
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    companion object {
        /** 4096² ARGB_8888 ≈ 64 MB — the ceiling for tiled decoding. */
        private const val MAX_PIXELS = 16_000_000L

        fun scaleFiltered(src: Bitmap, width: Int, height: Int): Bitmap {
            val dstWidth = width.coerceIn(1, src.width.coerceAtLeast(1))
            val dstHeight = height.coerceIn(1, src.height.coerceAtLeast(1))
            if (src.width == dstWidth && src.height == dstHeight) return src
            var current = src
            while (current.width / 2 >= dstWidth && current.height / 2 >= dstHeight) {
                val half = Bitmap.createScaledBitmap(
                    current,
                    current.width / 2,
                    current.height / 2,
                    true,
                )
                if (current !== src) current.recycle()
                current = half
            }
            val result = Bitmap.createScaledBitmap(current, dstWidth, dstHeight, true)
            if (current !== src && current !== result) current.recycle()
            return result
        }
    }
}
