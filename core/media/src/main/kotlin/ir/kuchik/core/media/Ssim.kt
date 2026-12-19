package ir.kuchik.core.media

import android.graphics.Bitmap

object Ssim {

    private const val WINDOW = 8
    private const val C1 = 6.5025
    private const val C2 = 58.5225

    fun of(a: Bitmap, b: Bitmap): Float {
        val width = minOf(a.width, b.width)
        val height = minOf(a.height, b.height)
        if (width < WINDOW || height < WINDOW) return 1f
        val lumaA = luma(a, width, height)
        val lumaB = luma(b, width, height)
        var total = 0.0
        var windows = 0
        var y = 0
        while (y + WINDOW <= height) {
            var x = 0
            while (x + WINDOW <= width) {
                total += windowSsim(lumaA, lumaB, width, x, y)
                windows++
                x += WINDOW
            }
            y += WINDOW
        }
        return if (windows == 0) 1f else (total / windows).toFloat()
    }

    private fun windowSsim(a: IntArray, b: IntArray, stride: Int, x0: Int, y0: Int): Double {
        var sumA = 0.0
        var sumB = 0.0
        var sumAA = 0.0
        var sumBB = 0.0
        var sumAB = 0.0
        for (y in y0 until y0 + WINDOW) {
            val row = y * stride
            for (x in x0 until x0 + WINDOW) {
                val va = a[row + x].toDouble()
                val vb = b[row + x].toDouble()
                sumA += va
                sumB += vb
                sumAA += va * va
                sumBB += vb * vb
                sumAB += va * vb
            }
        }
        val n = (WINDOW * WINDOW).toDouble()
        val meanA = sumA / n
        val meanB = sumB / n
        val varA = sumAA / n - meanA * meanA
        val varB = sumBB / n - meanB * meanB
        val cov = sumAB / n - meanA * meanB
        return ((2 * meanA * meanB + C1) * (2 * cov + C2)) /
            ((meanA * meanA + meanB * meanB + C1) * (varA + varB + C2))
    }

    private fun luma(bitmap: Bitmap, width: Int, height: Int): IntArray {
        val scaled = if (bitmap.width == width && bitmap.height == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val pixels = IntArray(width * height)
        scaled.getPixels(pixels, 0, width, 0, 0, width, height)
        val out = IntArray(pixels.size)
        for (i in pixels.indices) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            out[i] = (0.299 * r + 0.587 * g + 0.114 * b).toInt()
        }
        if (scaled !== bitmap) scaled.recycle()
        return out
    }

    fun colorfulness(bitmap: Bitmap, sample: Int = 64): Int {
        val scaled = Bitmap.createScaledBitmap(
            bitmap,
            minOf(bitmap.width, sample).coerceAtLeast(1),
            minOf(bitmap.height, sample).coerceAtLeast(1),
            true,
        )
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        val buckets = HashSet<Int>()
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            buckets.add(((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3))
        }
        if (scaled !== bitmap) scaled.recycle()
        return buckets.size
    }

    fun meanSquareError(a: Bitmap, b: Bitmap): Double {
        val width = minOf(a.width, b.width)
        val height = minOf(a.height, b.height)
        val la = luma(a, width, height)
        val lb = luma(b, width, height)
        var sum = 0.0
        for (i in la.indices) {
            val d = (la[i] - lb[i]).toDouble()
            sum += d * d
        }
        return sum / la.size
    }

    fun psnr(a: Bitmap, b: Bitmap): Double {
        val mse = meanSquareError(a, b)
        return if (mse == 0.0) 99.0 else 10 * kotlin.math.log10(255.0 * 255.0 / mse)
    }
}
