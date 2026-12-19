package ir.kuchik.core.media

import android.content.Context
import android.net.Uri
import java.io.InputStream

/**
 * Animated images must never be re-encoded by Kuchik.
 *
 * `BitmapFactory` returns the first frame only, so a "compressed" animated GIF or
 * animated WebP silently loses every other frame - the file gets smaller and the
 * user loses their animation without any warning. We detect them and keep the
 * original instead, saying so.
 */
object AnimatedImages {

    private const val SNIFF_BYTES = 64

    fun isAnimated(context: Context, uri: Uri, mime: String?): Boolean = runCatching {
        if (mime != null && mime.equals("image/gif", ignoreCase = true)) return true
        val header = context.contentResolver.openInputStream(uri)?.use(::sniff) ?: return false
        when {
            header.isEmpty() -> false
            header.ascii(0, 4) == "RIFF" && header.ascii(8, 4) == "WEBP" -> webpIsAnimated(header)
            header.ascii(0, 6).startsWith("GIF8") -> true
            else -> false
        }
    }.getOrDefault(false)

    private fun sniff(stream: InputStream): ByteArray {
        val buffer = ByteArray(SNIFF_BYTES)
        var read = 0
        while (read < SNIFF_BYTES) {
            val step = stream.read(buffer, read, SNIFF_BYTES - read)
            if (step <= 0) break
            read += step
        }
        return if (read == SNIFF_BYTES) buffer else buffer.copyOf(read)
    }

    /** RIFF[4] size[4] WEBP[4] then either VP8X (with the animation flag) or a static chunk. */
    private fun webpIsAnimated(header: ByteArray): Boolean {
        if (header.ascii(12, 4) != "VP8X") return false
        // VP8X: flags byte (bit 1 = animation) then 3 reserved bytes, 3-byte canvas width/height.
        if (header.size < 21) return false
        return (header[20].toInt() and 0x02) != 0
    }

    private fun ByteArray.ascii(offset: Int, length: Int): String {
        if (offset + length > size) return ""
        return String(this, offset, length, Charsets.US_ASCII)
    }
}
