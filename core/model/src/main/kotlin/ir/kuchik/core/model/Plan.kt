package ir.kuchik.core.model

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Every pixel and every bit Kuchik writes is derived here, from the real source file.
 *
 * Why this file exists: the first version of the presets pinned absolute numbers
 * (1080p / 4 Mbit/s). That upscaled 480p clips, produced files larger than the
 * original for already-compressed videos, and made the estimate card a guess.
 * A plan is now always a function of (source, intent) - never a constant.
 */
enum class QualityTier { HIGH, BALANCED, SMALLEST }

object VideoPlan {

    /** Below this, video is unwatchable on any phone; we would rather keep the original. */
    const val MIN_SHORT_SIDE = 240
    const val MIN_KBPS = 80
    const val DEFAULT_FPS = 30
    const val MAX_FPS = 60
    const val MIN_FPS = 12

    /** Hard rule of the product: a compressed file is never bigger than its source. */
    const val SHRINK_MARGIN = 0.80

    /** Bits per pixel per frame for H.264 - the reference codec. */
    private fun baseBpp(tier: QualityTier): Double = when (tier) {
        QualityTier.HIGH -> 0.075
        QualityTier.BALANCED -> 0.045
        QualityTier.SMALLEST -> 0.028
    }

    /** HEVC and AV1 reach the same quality with fewer bits. */
    private fun codecFactor(codec: VidCodec): Double = when (codec) {
        VidCodec.H264 -> 1.0
        VidCodec.HEVC -> 0.65
        VidCodec.AV1 -> 0.5
    }

    /**
     * The short side is the honest resolution knob: portrait and landscape clips
     * with the same short side look the same, and the result never exceeds the source.
     */
    fun shortSide(info: VideoInfo, requested: Int?): Int {
        val source = info.shortSide.coerceAtLeast(2)
        val want = requested ?: return source
        return want.coerceIn(MIN_SHORT_SIDE, source)
    }

    fun isDownscale(info: VideoInfo, requested: Int?): Boolean =
        requested != null && requested.coerceAtLeast(MIN_SHORT_SIDE) < info.shortSide

    fun fps(info: VideoInfo, cap: Int?): Int {
        val source = info.fps.takeIf { it > 1f }?.roundToInt() ?: DEFAULT_FPS
        return minOf(source, cap ?: MAX_FPS).coerceIn(MIN_FPS, MAX_FPS)
    }

    private fun safeAspect(info: VideoInfo): Float =
        if (info.height <= 0 || info.width <= 0) 16f / 9f else info.aspect.coerceIn(0.05f, 20f)

    /** Output width for a given short side, keeping the source aspect ratio. */
    fun widthFor(info: VideoInfo, shortSide: Int): Int {
        val aspect = safeAspect(info)
        val width = if (aspect >= 1f) shortSide * aspect else shortSide.toFloat()
        return width.roundToInt().coerceAtLeast(2)
    }

    /** Output height for a given short side, keeping the source aspect ratio. */
    fun heightFor(info: VideoInfo, shortSide: Int): Int {
        val aspect = safeAspect(info)
        val height = if (aspect >= 1f) shortSide.toFloat() else shortSide / aspect
        return height.roundToInt().coerceAtLeast(2)
    }

    fun pixels(info: VideoInfo, shortSide: Int): Long =
        max(1L, widthFor(info, shortSide).toLong()) * max(1L, heightFor(info, shortSide).toLong())

    /** Bits/s that this preset would use at this resolution, before the source cap. */
    fun autoKbps(info: VideoInfo, shortSide: Int, fps: Int, codec: VidCodec, tier: QualityTier): Int {
        val bpp = baseBpp(tier) * codecFactor(codec)
        val bits = pixels(info, shortSide).toDouble() * fps * bpp
        return (bits / 1000.0).roundToInt()
    }

    /** How many video bits/s fit in a byte budget. */
    fun targetKbps(targetBytes: Long, durationSec: Double, audioKbps: Int): Int {
        val seconds = durationSec.coerceAtLeast(0.1)
        val totalKbps = targetBytes.toDouble() * 8.0 * 0.96 / seconds / 1000.0
        return (totalKbps - audioKbps).roundToInt()
    }

    /** The source's own bitrate is the ceiling: compression may never add bits. */
    fun sourceCeilingKbps(info: VideoInfo): Int? =
        info.bitrate.takeIf { it > 0 }?.let { (it / 1000.0 * SHRINK_MARGIN).roundToInt() }

    /**
     * The single resolver used by both the engine and the estimate card, so the
     * number the user sees before pressing the button is the number that gets encoded.
     *
     * @param audioKbps audio bitrate of the chosen audio mode
     * @param durationSec real output duration (trim and speed already applied)
     */
    fun kbps(info: VideoInfo, params: Params.Video, audioKbps: Int, durationSec: Double): Int {
        val shortSide = shortSide(info, params.height)
        val derived = params.targetBytes?.takeIf { it > 0 }
            ?.let { targetKbps(it, durationSec, audioKbps) }
            ?: params.videoKbps?.takeIf { it > 0 }
            ?: autoKbps(
                info = info,
                shortSide = shortSide,
                fps = fps(info, params.fps),
                codec = params.codec,
                tier = params.tier,
            )
        val ceiling = sourceCeilingKbps(info)
        val bounded = derived.coerceAtLeast(MIN_KBPS)
        // The source is the ceiling: a 900 kbit/s clip never leaves here at 6 Mbit/s.
        return if (ceiling != null && ceiling > 0) {
            minOf(bounded, ceiling).coerceAtLeast(1)
        } else {
            bounded
        }
    }

    /**
     * True when compressing cannot honestly help: the source is already small at
     * this resolution, so we keep the original and say so instead of shipping a
     * bigger file.
     */
    fun alreadySmall(info: VideoInfo, params: Params.Video): Boolean {
        val wantsResize = isDownscale(info, params.height)
        val wantsTrim = params.trim != null || params.speed != 1f
        val wantsReencodeCodec = params.codec != VidCodec.H264 && params.hdrToSdr
        if (wantsResize || wantsTrim || wantsReencodeCodec) return false
        val budget = params.targetBytes
        if (budget != null && budget > 0) return info.bytes <= budget / 2
        return info.bytes <= SMALL_VIDEO_BYTES && info.shortSide <= SMALL_VIDEO_SHORT_SIDE
    }

    private const val SMALL_VIDEO_BYTES = 1_500_000L
    private const val SMALL_VIDEO_SHORT_SIDE = 720
}

object ImagePlan {

    /**
     * No image leaves this app at quality below this. Below ~55 WebP/JPEG shows
     * blocking on faces and Persian text; we shrink pixels instead (P0-6).
     */
    const val QUALITY_FLOOR = 55
    const val QUALITY_CEILING = 100

    /** Same rule as video: never ship something bigger than what came in. */
    const val SHRINK_MARGIN = 0.97

    fun clampQuality(quality: Int): Int = quality.coerceIn(QUALITY_FLOOR, QUALITY_CEILING)

    /** Formats that carry transparency and therefore must not be flattened to JPEG. */
    fun keepsAlpha(format: ImgFormat): Boolean =
        format == ImgFormat.PNG || format == ImgFormat.WEBP_LOSSLESS || format == ImgFormat.WEBP_LOSSY

    /**
     * A byte budget can never exceed the source: asking for "10 MB" on a 1 MB
     * photo must not make the app aim higher than the file already is.
     */
    fun targetFor(info: ImageInfo?, requested: Long?): Long? {
        val want = requested?.takeIf { it > 0 } ?: return null
        val source = info?.bytes?.takeIf { it > 0 } ?: return want
        return minOf(want, (source * SHRINK_MARGIN).toLong().coerceAtLeast(1L))
    }

    /**
     * The user explicitly asked for a transform (resize, crop, rotate, watermark,
     * format change). In that case keep the result even if it is larger - it is
     * what was requested - but never silently.
     */
    fun forcedTransform(before: Params.Image, after: Params.Image): Boolean =
        before.crop != null || before.rotation != 0 ||
            before.watermark != null || before.maxSide != after.maxSide

    /** Keep the original file when the encode did not actually save anything. */
    fun shouldKeepOriginal(before: Long, after: Long, forced: Boolean): Boolean {
        if (forced) return false
        if (before <= 0L) return false
        return after >= (before * SHRINK_MARGIN).toLong()
    }
}
