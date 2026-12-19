package ir.kuchik.core.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import ir.kuchik.core.model.ImageInfo
import ir.kuchik.core.model.ImageSuggestion
import ir.kuchik.core.model.ImgFormat
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.SuggestionReason
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream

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

    override suspend fun estimate(uri: Uri, p: Params.Image): Long = withContext(MediaPool.images) {
        val info = decoder.bounds(uri)
        val sample = decoder.decodeCenterSquare(uri, 512)
        val prepared = ImageTransforms.apply(sample, p.crop, p.rotation, false, p.maxSide)
        val encodedBytes = try {
            ByteArrayOutputStream().use { buffer ->
                encoders.encode(prepared, p.format, p.quality, buffer)
                buffer.size().toLong()
            }
        } finally {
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
        (encodedBytes * fullPixels / samplePixels).coerceAtLeast(encodedBytes)
    }

    override suspend fun compress(
        uri: Uri,
        p: Params.Image,
        out: OutputStream,
        onProgress: (Float) -> Unit,
    ) = withContext(MediaPool.images) {
        val info = probeBlocking(uri)
        onProgress(0.02f)
        val decodeLimit = p.maxSide ?: if (info.isHuge) 8192 else null
        val decoded = decoder.decode(uri, decodeLimit)
        currentCoroutineContext().ensureActive()
        onProgress(0.25f)
        val transform = ImageTransforms.apply(decoded, p.crop, p.rotation, false, p.maxSide)
        if (transform !== decoded) decoded.recycle()
        currentCoroutineContext().ensureActive()
        val stamped = p.watermark?.takeIf { it.usable }?.let { WatermarkPainter.apply(transform, it) }
        val work = stamped ?: transform
        if (stamped != null && stamped !== transform) transform.recycle()
        onProgress(0.4f)

        val tmp = File.createTempFile("kuchik_out_", ".bin", context.cacheDir)
        try {
            val target = p.targetBytes
            if (target == null || target <= 0L) {
                tmp.outputStream().buffered().use { encoders.encode(work, p.format, p.quality, it) }
            } else {
                searchQuality(work, p, target, tmp, onProgress)
            }
            currentCoroutineContext().ensureActive()
            exif.applyPolicy(uri, tmp, p.exif)
            onProgress(0.92f)
            tmp.inputStream().use { it.copyTo(out, DEFAULT_BUFFER_SIZE) }
            onProgress(1f)
        } finally {
            tmp.delete()
            work.recycle()
        }
    }

    private suspend fun searchQuality(
        source: Bitmap,
        p: Params.Image,
        target: Long,
        dest: File,
        onProgress: (Float) -> Unit,
    ): Int {
        var work = source
        repeat(MAX_SHRINK_ROUNDS) { round ->
            var low = 1
            var high = 100
            var bestQuality = 0
            var iterations = 0
            while (low <= high && iterations < MAX_ITERATIONS) {
                currentCoroutineContext().ensureActive()
                iterations++
                val quality = (low + high) / 2
                val size = encodeToFile(work, p, quality, dest)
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
                encodeToFile(work, p, bestQuality, dest)
                return bestQuality
            }
            if (round < MAX_SHRINK_ROUNDS - 1) {
                work = ImageTransforms.scaleBy(work, 0.9f)
            }
        }
        encodeToFile(work, p, 1, dest)
        return 1
    }

    private fun encodeToFile(bitmap: Bitmap, p: Params.Image, quality: Int, file: File): Long {
        file.outputStream().buffered().use { encoders.encode(bitmap, p.format, quality, it) }
        return file.length()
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
                encoders.encode(prepared, p.format, p.quality, buffer)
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
            ImageSuggestion(ImgFormat.WEBP_LOSSY, balancedQuality(sample), SuggestionReason.PHOTO)
        }
        sample.recycle()
        suggestion
    }

    private fun balancedQuality(reference: Bitmap): Int {
        var low = 35
        var high = 96
        var best = 35
        while (low <= high) {
            val quality = (low + high) / 2
            val bytes = ByteArrayOutputStream().use { buffer ->
                encoders.encode(reference, ImgFormat.WEBP_LOSSY, quality, buffer)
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
        return best.coerceIn(35, 96)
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
    }
}
