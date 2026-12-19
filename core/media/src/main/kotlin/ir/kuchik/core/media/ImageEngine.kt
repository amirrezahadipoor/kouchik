package ir.kuchik.core.media

import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImageSuggestion
import ir.kuchik.core.model.Params
import java.io.OutputStream

interface ImageEngine {
    suspend fun probe(uri: Uri): ImageInfo
    suspend fun estimate(uri: Uri, p: Params.Image): Long
    suspend fun compress(uri: Uri, p: Params.Image, out: OutputStream, onProgress: (Float) -> Unit)
    suspend fun preview(uri: Uri, p: Params.Image, maxSide: Int = 1600): ImageBitmap
    suspend fun suggest(uri: Uri): ImageSuggestion

    fun trimPreviewCache() {}
}
