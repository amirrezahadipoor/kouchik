package ir.kuchik.core.model

/**
 * Raw, input-independent part of a preset.
 *
 * A preset says *what the user wants* (how aggressive, which target app), never
 * absolute pixels or bitrates: those live in [VideoPlan] / [ImagePlan] and are
 * derived from the actual source file. A 480p clip stays 480p, a 4K clip becomes
 * 1080p, and nothing is ever upscaled.
 */
data class PresetSpec(
    val id: String,
    val tier: QualityTier,
    /** Image defaults; [Params.Image.targetBytes] is set from [imageTargetBytes]. */
    val image: Params.Image,
    val imageTargetBytes: Long? = null,
    /** Target short side in pixels, null = keep the source resolution. */
    val videoShortSide: Int? = null,
    /** Fixed bits/s, null = derived from resolution + codec + tier. */
    val videoKbps: Int? = null,
    val videoFpsCap: Int? = null,
    val videoAudio: AudioMode = AudioMode.KEEP,
    val videoTargetBytes: Long? = null,
)

object Presets {

    /**
     * The id strings are stored in settings and in saved custom presets, so they
     * must never change; only their meaning may improve.
     */
    fun spec(id: String): PresetSpec = when (id) {
        PresetId.HIGH -> PresetSpec(
            id = PresetId.HIGH,
            tier = QualityTier.HIGH,
            image = Params.Image(format = ImgFormat.JPEG, quality = 92),
            videoShortSide = null,
            videoAudio = AudioMode.AAC_128,
        )

        PresetId.SMALLEST -> PresetSpec(
            id = PresetId.SMALLEST,
            tier = QualityTier.SMALLEST,
            image = Params.Image(format = ImgFormat.JPEG, quality = 68, maxSide = 1600),
            videoShortSide = 480,
            videoKbps = 900,
            videoFpsCap = 24,
            videoAudio = AudioMode.AAC_64,
        )

        PresetId.MESSENGER -> PresetSpec(
            id = PresetId.MESSENGER,
            tier = QualityTier.BALANCED,
            image = Params.Image(format = ImgFormat.JPEG, quality = 86, maxSide = 1920),
            imageTargetBytes = 8_000_000,
            videoShortSide = 720,
            videoFpsCap = 30,
            videoAudio = AudioMode.AAC_96,
            videoTargetBytes = 60_000_000,
        )

        PresetId.EMAIL -> PresetSpec(
            id = PresetId.EMAIL,
            tier = QualityTier.BALANCED,
            image = Params.Image(format = ImgFormat.JPEG, quality = 78, maxSide = 1600),
            imageTargetBytes = 1_500_000,
            videoShortSide = 480,
            videoKbps = 700,
            videoFpsCap = 24,
            videoAudio = AudioMode.AAC_64,
            videoTargetBytes = 10_000_000,
        )

        PresetId.WEB -> PresetSpec(
            id = PresetId.WEB,
            tier = QualityTier.SMALLEST,
            image = Params.Image(format = ImgFormat.JPEG, quality = 74, maxSide = 1600),
            imageTargetBytes = 400_000,
            videoShortSide = 720,
            videoKbps = 1_200,
            videoFpsCap = 24,
            videoAudio = AudioMode.AAC_96,
        )

        else -> PresetSpec(
            id = PresetId.BALANCED,
            tier = QualityTier.BALANCED,
            image = Params.Image(format = ImgFormat.JPEG, quality = 82),
            videoShortSide = 1080,
            videoAudio = AudioMode.AAC_96,
        )
    }

    fun image(id: String): Params.Image {
        val spec = spec(id)
        return spec.image.copy(targetBytes = spec.imageTargetBytes)
    }

    fun video(id: String): Params.Video {
        val spec = spec(id)
        return Params.Video(
            codec = VidCodec.H264,
            height = spec.videoShortSide,
            videoKbps = spec.videoKbps,
            targetBytes = spec.videoTargetBytes,
            fps = spec.videoFpsCap,
            audio = spec.videoAudio,
            tier = spec.tier,
        )
    }

    val primary: List<String> = listOf(PresetId.HIGH, PresetId.BALANCED, PresetId.SMALLEST)

    val all: List<String> = primary + listOf(PresetId.MESSENGER, PresetId.EMAIL, PresetId.WEB)
}

object AutoShrink {

    private const val IMAGE_BYTES = 150_000L
    private const val IMAGE_LONG_SIDE = 1600
    private const val VIDEO_BYTES = 1_500_000L
    private const val VIDEO_SHORT_SIDE = 720

    fun skipImage(bytes: Long, longSide: Int): Boolean =
        bytes in 1..IMAGE_BYTES && longSide <= IMAGE_LONG_SIDE

    fun skipVideo(bytes: Long, shortSide: Int): Boolean =
        bytes in 1..VIDEO_BYTES && shortSide <= VIDEO_SHORT_SIDE
}
