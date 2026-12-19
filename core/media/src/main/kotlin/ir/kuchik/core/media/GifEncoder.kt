package ir.kuchik.core.media

import android.graphics.Bitmap
import java.io.OutputStream

class GifEncoder(private val maxColors: Int = 256) {

    fun encode(frames: List<Bitmap>, delayMs: Int, maxWidth: Int, out: OutputStream) {
        if (frames.isEmpty()) return
        val scaled = frames.map { scale(it, maxWidth) }
        try {
            val width = scaled.first().width
            val height = scaled.first().height
            val palette = GifPalette.build(scaled, maxColors)
            val bits = GifPalette.bits(palette.size)
            header(out, width, height, palette, bits)
            loop(out)
            val cache = HashMap<Int, Int>(4096)
            scaled.forEach { frame ->
                control(out, delayMs.coerceIn(20, 1000))
                image(out, width, height, bits, GifPalette.indices(frame, palette, cache))
            }
            out.write(0x3B)
            out.flush()
        } finally {
            // `scale` may hand back the caller's bitmap, so only drop the copies we own.
            val originals = frames.toHashSet()
            scaled.forEach { frame -> if (frame !in originals) frame.recycle() }
        }
    }

    private fun scale(bitmap: Bitmap, maxWidth: Int): Bitmap {
        val argb = bitmap.copy(Bitmap.Config.ARGB_8888, false) ?: bitmap
        if (argb.width <= maxWidth) return argb
        val height = (argb.height.toLong() * maxWidth / argb.width).toInt().coerceAtLeast(1)
        val scaledFrame = Bitmap.createScaledBitmap(argb, maxWidth, height, true)
        if (scaledFrame !== argb && argb !== bitmap) argb.recycle()
        return scaledFrame
    }

    private fun header(out: OutputStream, width: Int, height: Int, palette: IntArray, bits: Int) {
        out.write("GIF89a".toByteArray())
        short(out, width)
        short(out, height)
        out.write(0x80 or (bits - 1) or 0x70)
        out.write(0)
        out.write(0)
        for (index in 0 until (1 shl bits)) {
            val color = if (index < palette.size) palette[index] else 0
            out.write((color shr 16) and 0xFF)
            out.write((color shr 8) and 0xFF)
            out.write(color and 0xFF)
        }
    }

    private fun loop(out: OutputStream) {
        out.write(0x21)
        out.write(0xFF)
        out.write(11)
        out.write("NETSCAPE2.0".toByteArray())
        out.write(3)
        out.write(1)
        short(out, 0)
        out.write(0)
    }

    private fun control(out: OutputStream, delayMs: Int) {
        out.write(0x21)
        out.write(0xF9)
        out.write(4)
        out.write(0x04)
        short(out, delayMs / 10)
        out.write(0)
        out.write(0)
    }

    private fun image(out: OutputStream, width: Int, height: Int, bits: Int, indices: ByteArray) {
        out.write(0x2C)
        short(out, 0)
        short(out, 0)
        short(out, width)
        short(out, height)
        out.write(0)
        out.write(bits)
        GifLzw.write(indices, bits, out)
    }

    private fun short(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }
}
