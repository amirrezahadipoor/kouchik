package ir.kuchik.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.compose.ui.graphics.asAndroidBitmap
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.Params
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.coroutineContext

class PdfExporter(
    private val context: Context,
    private val images: ImageEngine,
) {

    suspend fun export(uris: List<Uri>, out: File, onProgress: (Float) -> Unit = {}): Int =
        withContext(Dispatchers.IO) {
            val document = PdfDocument()
            try {
                uris.forEachIndexed { index, uri ->
                    coroutineContext.ensureActive()
                    val bitmap = images
                        .preview(uri, Params.Image(format = ImgFormat.PNG, quality = 100), PAGE_WIDTH)
                        .asAndroidBitmap()
                    val page = document.startPage(
                        PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create(),
                    )
                    drawFit(page.canvas, bitmap)
                    document.finishPage(page)
                    onProgress((index + 1f) / uris.size)
                }
                out.parentFile?.mkdirs()
                out.outputStream().use { document.writeTo(it) }
            } finally {
                document.close()
            }
            uris.size
        }

    private fun drawFit(canvas: Canvas, bitmap: Bitmap) {
        canvas.drawColor(Color.WHITE)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val scale = minOf(
            PAGE_WIDTH.toFloat() / bitmap.width,
            PAGE_HEIGHT.toFloat() / bitmap.height,
        )
        val width = (bitmap.width * scale).toInt()
        val height = (bitmap.height * scale).toInt()
        val left = (PAGE_WIDTH - width) / 2
        val top = (PAGE_HEIGHT - height) / 2
        canvas.drawBitmap(bitmap, null, Rect(left, top, left + width, top + height), paint)
    }

    private companion object {
        const val PAGE_WIDTH = 1240
        const val PAGE_HEIGHT = 1754
    }
}
