package ir.kuchik.core.media

import android.graphics.Bitmap

object GifPalette {

    fun build(frames: List<Bitmap>, maxColors: Int): IntArray {
        val samples = sample(frames)
        var buckets = listOf(samples)
        while (buckets.size < maxColors) {
            val index = buckets.indices
                .filter { buckets[it].size > 1 }
                .maxByOrNull { spread(buckets[it]) } ?: break
            val split = split(buckets[index])
            buckets = buckets.toMutableList().apply {
                set(index, split.first)
                add(split.second)
            }
        }
        val palette = buckets.map(::average).distinct().toIntArray()
        return if (palette.isEmpty()) intArrayOf(0) else palette
    }

    fun bits(size: Int): Int {
        var bits = 2
        while ((1 shl bits) < size && bits < 8) bits++
        return bits
    }

    fun indices(frame: Bitmap, palette: IntArray, cache: HashMap<Int, Int>): ByteArray {
        val pixels = IntArray(frame.width * frame.height)
        frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
        val out = ByteArray(pixels.size)
        for (index in pixels.indices) {
            val rgb = pixels[index] and 0xFFFFFF
            val known = cache[rgb]
            out[index] = if (known != null) {
                known.toByte()
            } else {
                val nearest = nearest(rgb, palette)
                cache[rgb] = nearest
                nearest.toByte()
            }
        }
        return out
    }

    private fun nearest(rgb: Int, palette: IntArray): Int {
        var best = 0
        var bestDistance = Int.MAX_VALUE
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        palette.forEachIndexed { index, color ->
            val dr = ((color shr 16) and 0xFF) - r
            val dg = ((color shr 8) and 0xFF) - g
            val db = (color and 0xFF) - b
            val distance = dr * dr + dg * dg + db * db
            if (distance < bestDistance) {
                bestDistance = distance
                best = index
            }
        }
        return best
    }

    private fun sample(frames: List<Bitmap>): IntArray {
        val samples = ArrayList<Int>(TARGET)
        val perFrame = (TARGET / frames.size).coerceAtLeast(64)
        frames.forEach { frame ->
            val pixels = IntArray(frame.width * frame.height)
            frame.getPixels(pixels, 0, frame.width, 0, 0, frame.width, frame.height)
            val stride = (pixels.size / perFrame).coerceAtLeast(1)
            var index = 0
            while (index < pixels.size && samples.size < TARGET) {
                val pixel = pixels[index]
                if (pixel ushr 24 > 8) samples.add(pixel and 0xFFFFFF)
                index += stride
            }
        }
        return if (samples.isEmpty()) intArrayOf(0) else samples.toIntArray()
    }

    private fun spread(pixels: IntArray): Int {
        var widest = 0
        intArrayOf(16, 8, 0).forEach { shift ->
            var min = 255
            var max = 0
            pixels.forEach { color ->
                val value = (color shr shift) and 0xFF
                if (value < min) min = value
                if (value > max) max = value
            }
            if (max - min > widest) widest = max - min
        }
        return widest
    }

    private fun split(pixels: IntArray): Pair<IntArray, IntArray> {
        var shift = 16
        var widest = -1
        intArrayOf(16, 8, 0).forEach { candidate ->
            var min = 255
            var max = 0
            pixels.forEach { color ->
                val value = (color shr candidate) and 0xFF
                if (value < min) min = value
                if (value > max) max = value
            }
            if (max - min > widest) {
                widest = max - min
                shift = candidate
            }
        }
        val sorted = pixels.sortedBy { (it shr shift) and 0xFF }
        val middle = sorted.size / 2
        return sorted.subList(0, middle).toIntArray() to sorted.subList(middle, sorted.size).toIntArray()
    }

    private fun average(pixels: IntArray): Int {
        var red = 0L
        var green = 0L
        var blue = 0L
        pixels.forEach { color ->
            red += (color shr 16) and 0xFF
            green += (color shr 8) and 0xFF
            blue += color and 0xFF
        }
        val size = pixels.size.coerceAtLeast(1)
        return ((red / size).toInt() shl 16) or ((green / size).toInt() shl 8) or (blue / size).toInt()
    }

    private const val TARGET = 4096
}
