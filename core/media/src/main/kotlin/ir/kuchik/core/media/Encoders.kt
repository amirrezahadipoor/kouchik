package ir.kuchik.core.media

import android.graphics.Bitmap
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build
import androidx.heifwriter.HeifWriter
import ir.kuchik.core.model.ImgFormat
import java.io.File
import java.io.OutputStream

class Encoders(private val cacheDir: File) {

    fun supportsHeic(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && hasHardwareHevc()

    private fun hasHardwareHevc(): Boolean = runCatching {
        MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.any { info ->
            info.isEncoder &&
                info.supportedTypes.any { it.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) } &&
                !info.name.startsWith("OMX.google.") &&
                !info.name.contains("sw.", ignoreCase = true)
        }
    }.getOrDefault(false)

    /**
     * Encodes and returns the format that was really used.
     *
     * The caller must name the output file after this value, not after the
     * requested format: HEIC falls back to JPEG and WebP-lossless falls back to
     * PNG below API 30, and a `.heic` file full of JPEG bytes breaks every app
     * it is shared with (P0-9).
     */
    fun encode(bitmap: Bitmap, format: ImgFormat, quality: Int, out: OutputStream): ImgFormat {
        if (format == ImgFormat.HEIC && supportsHeic()) {
            encodeHeic(bitmap, quality, out)
            return ImgFormat.HEIC
        }
        val target = if (format == ImgFormat.HEIC) ImgFormat.JPEG else format
        val used = if (format == ImgFormat.WEBP_LOSSLESS &&
            Build.VERSION.SDK_INT < Build.VERSION_CODES.R
        ) {
            ImgFormat.PNG
        } else {
            target
        }
        val ok = bitmap.compress(compressFormat(used), quality.coerceIn(1, 100), out)
        require(ok) { "encode failed" }
        return used
    }

    private fun compressFormat(format: ImgFormat): Bitmap.CompressFormat = when (format) {
        ImgFormat.JPEG, ImgFormat.HEIC -> Bitmap.CompressFormat.JPEG
        ImgFormat.PNG -> Bitmap.CompressFormat.PNG
        ImgFormat.WEBP_LOSSY -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }

        // Below API 30 WEBP is always lossy, so keep the promise of "lossless" with PNG.
        ImgFormat.WEBP_LOSSLESS -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSLESS
        } else {
            Bitmap.CompressFormat.PNG
        }
    }

    private fun encodeHeic(bitmap: Bitmap, quality: Int, out: OutputStream) {
        val tmp = File.createTempFile("kuchik_", ".heic", cacheDir)
        val writer = try {
            HeifWriter.Builder(
                tmp.absolutePath,
                bitmap.width,
                bitmap.height,
                HeifWriter.INPUT_MODE_BITMAP,
            )
                .setQuality(quality.coerceIn(1, 100))
                .build()
        } catch (error: Throwable) {
            tmp.delete()
            throw error
        }
        try {
            writer.start()
            writer.addBitmap(bitmap)
            writer.stop(30_000)
            tmp.inputStream().use { it.copyTo(out, DEFAULT_BUFFER_SIZE) }
        } finally {
            runCatching { writer.close() }
            tmp.delete()
        }
    }
}
