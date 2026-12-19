package ir.kuchik.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Rect as AndroidRect
import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

class RegionPreview(private val context: Context) {

    private val decoder = BitmapDecoder(context)
    private val exif = ExifSupport(context)

    suspend fun load(uri: Uri, normalized: Rect, targetWidth: Int): ImageBitmap? =
        withContext(MediaPool.images) {
            val bounds = decoder.bounds(uri)
            val width = bounds.outWidth
            val height = bounds.outHeight
            if (width <= 0 || height <= 0) return@withContext null
            val left = (normalized.left.coerceIn(0f, 1f) * width).roundToInt()
            val top = (normalized.top.coerceIn(0f, 1f) * height).roundToInt()
            val right = (normalized.right.coerceIn(0f, 1f) * width).roundToInt()
            val bottom = (normalized.bottom.coerceIn(0f, 1f) * height).roundToInt()
            val rect = AndroidRect(
                left.coerceIn(0, width - 1),
                top.coerceIn(0, height - 1),
                right.coerceAtLeast(left + 1).coerceAtMost(width),
                bottom.coerceAtLeast(top + 1).coerceAtMost(height),
            )
            val sample = max(1, rect.width() / targetWidth.coerceAtLeast(1))
            val tile = decoder.decodeRegion(uri, rect, sample) ?: return@withContext null
            rotateTile(tile, orientationDegrees(uri))?.asImageBitmap()
        }

    private fun rotateTile(tile: Bitmap, degrees: Int): Bitmap =
        if (degrees == 0) tile else ImageTransforms.rotate(tile, degrees)

    private fun orientationDegrees(uri: Uri): Int = when (exif.orientation(uri)) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90
        ExifInterface.ORIENTATION_ROTATE_180 -> 180
        ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }
}
