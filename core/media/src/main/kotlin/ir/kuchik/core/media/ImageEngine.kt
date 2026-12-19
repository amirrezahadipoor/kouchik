package ir.kuchik.core.media

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImageSuggestion
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.Reason
import java.io.OutputStream

/**
 * What one image encode actually produced.
 *
 * The format matters as much as the size: HEIC falls back to JPEG and WebP
 * lossless falls back to PNG on older Android, so the file name and the MIME
 * type must come from here and not from what the user asked for (P0-9).
 */
sealed interface ImageResult {
    data class Written(val format: ImgFormat, val bytes: Long) : ImageResult
    data class Skipped(val reason: Reason, val bytes: Long) : ImageResult
}

interface ImageEngine {
    suspend fun probe(uri: Uri): ImageInfo
    suspend fun estimate(uri: Uri, p: Params.Image): Long
    suspend fun compress(
        uri: Uri,
        p: Params.Image,
        out: OutputStream,
        onProgress: (Float) -> Unit,
    ): ImageResult

    suspend fun preview(uri: Uri, p: Params.Image, maxSide: Int = 1600): ImageBitmap
    suspend fun suggest(uri: Uri): ImageSuggestion

    fun trimPreviewCache() {}
}
