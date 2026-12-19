package ir.kuchik.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImagePlan
import ir.kuchik.core.model.ImageSuggestion
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.Reason
import ir.kuchik.core.model.SuggestionReason
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import kotlin.math.ceil
import kotlin.math.roundToInt

class ImageEngineImpl(private val context: Context) : ImageEngine {

    private val decoder = BitmapDecoder(context)
    private val encoders = Encoders(context.cacheDir)
    private val exif = ExifSupport(context)

    override suspend fun probe(uri: Uri): ImageInfo = withContext(MediaPool.images) {
        probeBlocking(uri)
    }

    private fun probeBlocking(uri: Uri): ImageInfo {
        val bounds = decoder.bounds(uri)
        val declared = runCatching {
            MediaBytes.of(context, uri)
        }.getOrNull() ?: 0L
        return ImageInfo(
            width = bounds.outWidth.coerceAtLeast(0),
            height = bounds.outHeight.coerceAtLeast(0),
            mime = bounds.outMimeType,
            bytes = declared.coerceAtLeast(0L),
            orientation = exif.orientation(uri),
            hasGps = exif.hasGps(uri),
        )
    }

    /**
     * The estimate is produced by encoding a real, small copy of the **actual
     * output** (same crop, rotation, format and quality) and scaling it by pixel
     * count - not by guessing a ratio (P0-7). It is still an estimate, and the UI
     * says so with «حدودی».
     */
    override suspend fun estimate(uri: Uri, p: Params.Image): Long = withContext(MediaPool.images) {
        val info = decoder.bounds(uri)
        val sample = decoder.decodeCenterSquare(uri, 512)
        val prepared = ImageTransforms.apply(sample, p.crop, p.rotation, false, p.maxSide)
        val flattened = flattenIfNeeded(prepared, p.format)
        val encodedBytes = try {
            ByteArrayOutputStream().use { buffer ->
                encoders.encode(flattened, p.format, ImagePlan.clampQuality(p.quality), buffer)
                buffer.size().toLong()
            }
        } finally {
            if (flattened !== prepared) flattened.recycle()
            if (prepared !== sample) prepared.recycle()
            sample.recycle()
        }
        val (outWidth, outHeight) = ImageTransforms.outputSize(
            info.outWidth to info.outHeight,
            p.crop,
            p.maxSide,
            p.rotation,
        )
        val samplePixels = (prepared.width.toLong() * prepared.height).coerceAtLeast(1L)
        val fullPixels = outWidth.toLong() * outHeight
        val scaled = (encodedBytes * fullPixels / samplePixels).coerceAtLeast(encodedBytes)
        // A byte budget caps what we can promise; so does the source itself.
        val capped = ImagePlan.targetFor(
            ImageInfo(
                width = info.outWidth,
                height = info.outHeight,
                mime = info.outMimeType,
                bytes = MediaBytes.of(context, uri),
                orientation = 0,
                hasGps = false,
            ),
            p.targetBytes,
        )
        if (capped != null) minOf(scaled, capped) else scaled
    }

    override suspend fun compress(
        uri: Uri,
        p: Params.Image,
        out: OutputStream,
        onProgress: (Float) -> Unit,
    ): ImageResult = withContext(MediaPool.images) {
        val info = probeBlocking(uri)
        if (AnimatedImages.isAnimated(context, uri, info.mime)) {
            // Re-encoding would silently drop every frame but the first.
            return@withContext ImageResult.Skipped(Reason.ANIMATED, info.bytes)
        }
        onProgress(0.02f)
        val decoded = decoder.decode(uri, decodeLimitFor(p, info))
        currentCoroutineContext().ensureActive()
        onProgress(0.25f)
        var transform = ImageTransforms.apply(decoded, p.crop, p.rotation, false, p.maxSide)
        if (transform !== decoded) decoded.recycle()
        currentCoroutineContext().ensureActive()
        val stamped = p.watermark?.takeIf { it.usable }?.let { WatermarkPainter.apply(transform, it) }
        if (stamped != null) {
            if (stamped !== transform) transform.recycle()
            transform = stamped
        }
        val flat = flattenIfNeeded(transform, p.format)
        if (flat !== transform) transform.recycle()
        val work = flat
        onProgress(0.4f)

        val tmp = File.createTempFile("kuchik_out_", ".bin", context.cacheDir)
        try {
            val target = ImagePlan.targetFor(info, p.targetBytes)
            val used = if (target == null || target <= 0L) {
                val quality = ImagePlan.clampQuality(p.quality)
                tmp.outputStream().buffered().use { encoders.encode(work, p.format, quality, it) }
            } else {
                searchQuality(work, p, target, tmp, onProgress)
            }
            currentCoroutineContext().ensureActive()
            exif.applyPolicy(uri, tmp, p.exif, used)
            onProgress(0.92f)
            tmp.inputStream().use { it.copyTo(out, DEFAULT_BUFFER_SIZE) }
            onProgress(1f)
            ImageResult.Written(used, tmp.length())
        } finally {
            tmp.delete()
            work.recycle()
        }
    }

    /**
     * Finds the best quality that fits [target].
     *
     * The quality never goes below [ImagePlan.QUALITY_FLOOR]: once the floor is
     * reached we shrink the pixels instead, because a small picture with visible
     * blocking looks worse than a slightly larger clean one (P0-6).
     */
    private suspend fun searchQuality(
        source: Bitmap,
        p: Params.Image,
        target: Long,
        dest: File,
        onProgress: (Float) -> Unit,
    ): ImgFormat {
        var work = source
        var lastUsed = encodedFormatOf(p.format)
        try {
            repeat(MAX_SHRINK_ROUNDS) { round ->
                val ceiling = ImagePlan.clampQuality(p.quality)
                var low = ImagePlan.QUALITY_FLOOR
                var high = ceiling
                var bestQuality = 0
                var iterations = 0
                while (low <= high && iterations < MAX_ITERATIONS) {
                    currentCoroutineContext().ensureActive()
                    iterations++
                    val quality = (low + high) / 2
                    val (size, used) = encodeToFile(work, p, quality, dest)
                    lastUsed = used
                    if (size <= target) {
                        bestQuality = quality
                        low = quality + 1
                    } else {
                        high = quality - 1
                    }
                    onProgress(
                        (0.4f + 0.04f * (iterations + round * MAX_ITERATIONS)).coerceAtMost(0.9f),
                    )
                }
                if (bestQuality > 0) {
                    return encodeToFile(work, p, bestQuality, dest).second
                }
                if (round < MAX_SHRINK_ROUNDS - 1) {
                    work = ImageTransforms.scaleBy(work, 0.9f)
                }
            }
            // The budget was not reachable even at the floor and the smallest
            // round: ship the floor encode, and the caller reports honestly that
            // the target was not met.
            return encodeToFile(work, p, ImagePlan.QUALITY_FLOOR, dest).second
        } finally {
            if (work !== source) work.recycle()
        }
    }

    private fun encodedFormatOf(format: ImgFormat): ImgFormat = format

    private fun encodeToFile(bitmap: Bitmap, p: Params.Image, quality: Int, file: File): Pair<Long, ImgFormat> {
        val used = file.outputStream().buffered().use { encoders.encode(bitmap, p.format, quality, it) }
        return file.length() to used
    }

    /**
     * JPEG has no alpha channel: encoding a transparent PNG as JPEG turns the
     * transparent area black on most devices. We lay it on white instead.
     */
    private fun flattenIfNeeded(bitmap: Bitmap, format: ImgFormat): Bitmap {
        val needsFlatten = format == ImgFormat.JPEG || format == ImgFormat.HEIC
        if (!needsFlatten || !bitmap.hasAlpha()) return bitmap
        val opaque = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(opaque).apply {
            drawColor(Color.WHITE)
            drawBitmap(bitmap, 0f, 0f, null)
        }
        return opaque
    }

    /**
     * Decoding at the *output* size loses the pixels the crop was going to throw
     * away. When a crop is active we decode wider, so the remaining region still
     * carries the requested resolution (P0-15).
     */
    private fun decodeLimitFor(p: Params.Image, info: ImageInfo): Int? {
        val pixelsCap = pixelBudgetSide(info)
        val maxSide = p.maxSide
        val crop = p.crop ?: return minOfNotNull(maxSide, pixelsCap)
        val keep = minOf(crop.width, crop.height).coerceIn(0.05f, 1f)
        val wanted = if (maxSide == null) {
            pixelsCap
        } else {
            ceil(maxSide / keep).toInt()
        }
        return minOfNotNull(wanted, pixelsCap)
    }

    private fun minOfNotNull(a: Int?, b: Int?): Int? = when {
        a == null -> b
        b == null -> a
        else -> minOf(a, b)
    }

    /** Keeps a single decode inside the heap of a 3 GB phone (P0-14). */
    private fun pixelBudgetSide(info: ImageInfo): Int {
        val longSide = maxOf(info.width, info.height).coerceAtLeast(1)
        val pixels = info.width.toLong() * info.height.toLong()
        if (pixels <= MAX_DECODE_PIXELS) return longSide
        val scale = kotlin.math.sqrt(MAX_DECODE_PIXELS.toDouble() / pixels.toDouble())
        return (longSide * scale).roundToInt().coerceAtLeast(1)
    }

    override suspend fun preview(uri: Uri, p: Params.Image, maxSide: Int): ImageBitmap {
        val key = "$uri|${p.hashCode()}|$maxSide"
        previews.get(key)?.let { return it }
        val decoded = decodePreview(uri, p, maxSide)
        previews.put(key, decoded)
        return decoded
    }

    private suspend fun decodePreview(uri: Uri, p: Params.Image, maxSide: Int): ImageBitmap =
        withContext(MediaPool.images) {
            val decoded = decoder.decode(uri, maxSide)
            var prepared = ImageTransforms.apply(decoded, p.crop, p.rotation, false, p.maxSide)
            val lossy = p.format == ImgFormat.JPEG ||
                p.format == ImgFormat.WEBP_LOSSY ||
                p.format == ImgFormat.HEIC
            if (lossy) {
                val buffer = ByteArrayOutputStream()
                encoders.encode(prepared, p.format, ImagePlan.clampQuality(p.quality), buffer)
                val bytes = buffer.toByteArray()
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { roundTripped ->
                    if (roundTripped !== prepared) prepared.recycle()
                    prepared = roundTripped
                }
            }
            prepared.asImageBitmap()
        }

    override fun trimPreviewCache() {
        previews.evictAll()
    }

    override suspend fun suggest(uri: Uri): ImageSuggestion = withContext(MediaPool.images) {
        val sample = decoder.decodeCenterSquare(uri, 512)
        val colors = Ssim.colorfulness(sample, 64)
        val suggestion = if (colors <= GRAPHIC_COLOR_LIMIT) {
            ImageSuggestion(ImgFormat.WEBP_LOSSLESS, 100, SuggestionReason.GRAPHIC)
        } else {
            ImageSuggestion(ImgFormat.JPEG, balancedQuality(sample), SuggestionReason.PHOTO)
        }
        sample.recycle()
        suggestion
    }

    private fun balancedQuality(reference: Bitmap): Int {
        var low = ImagePlan.QUALITY_FLOOR
        var high = 96
        var best = ImagePlan.QUALITY_FLOOR
        while (low <= high) {
            val quality = (low + high) / 2
            val bytes = ByteArrayOutputStream().use { buffer ->
                encoders.encode(reference, ImgFormat.JPEG, quality, buffer)
                buffer.toByteArray()
            }
            val candidate = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return best
            val score = Ssim.of(reference, candidate)
            candidate.recycle()
            if (score >= TARGET_SSIM) {
                best = quality
                low = quality + 1
            } else {
                high = quality - 1
            }
        }
        return best.coerceIn(ImagePlan.QUALITY_FLOOR, 96)
    }

    private companion object {
        val previews = object : android.util.LruCache<String, ImageBitmap>(
            (Runtime.getRuntime().maxMemory() / 8).toInt(),
        ) {
            override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
        }

        const val MAX_ITERATIONS = 7
        const val MAX_SHRINK_ROUNDS = 4
        const val GRAPHIC_COLOR_LIMIT = 1400
        const val TARGET_SSIM = 0.95f

        /** ~24 MP of ARGB_8888 is 96 MB - the ceiling we allow one decode to take. */
        const val MAX_DECODE_PIXELS = 24_000_000L
    }
}
