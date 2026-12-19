package ir.kuchik.core.model

object Presets {

    fun image(id: String): Params.Image = when (id) {
        PresetId.HIGH -> Params.Image(format = ImgFormat.WEBP_LOSSY, quality = 92)
        PresetId.SMALLEST -> Params.Image(format = ImgFormat.WEBP_LOSSY, quality = 60, maxSide = 1600)
        PresetId.MESSENGER -> Params.Image(quality = 86, maxSide = 1920, targetBytes = 8_000_000)
        PresetId.EMAIL -> Params.Image(quality = 78, maxSide = 1600, targetBytes = 1_500_000)
        PresetId.WEB -> Params.Image(quality = 74, maxSide = 1600, targetBytes = 400_000)
        else -> Params.Image(format = ImgFormat.WEBP_LOSSY, quality = 82, maxSide = 2560)
    }

    fun video(id: String): Params.Video = when (id) {
        PresetId.HIGH -> Params.Video(codec = VidCodec.H264, audio = AudioMode.AAC_128)
        PresetId.SMALLEST -> Params.Video(height = 480, videoKbps = 1_200, fps = 24, audio = AudioMode.AAC_64)
        PresetId.MESSENGER -> Params.Video(
            height = 720, videoKbps = 2_200, audio = AudioMode.AAC_96, targetBytes = 60_000_000,
        )
        PresetId.EMAIL -> Params.Video(
            height = 480, videoKbps = 800, audio = AudioMode.AAC_64, targetBytes = 10_000_000,
        )
        PresetId.WEB -> Params.Video(height = 720, videoKbps = 1_600, audio = AudioMode.AAC_96)
        else -> Params.Video(height = 1080, videoKbps = 4_000, audio = AudioMode.AAC_96)
    }

    val primary: List<String> = listOf(PresetId.HIGH, PresetId.BALANCED, PresetId.SMALLEST)

    val all: List<String> = primary + listOf(PresetId.MESSENGER, PresetId.EMAIL, PresetId.WEB)
}

object AutoShrink {

    private const val IMAGE_BYTES = 250_000L
    private const val IMAGE_LONG_SIDE = 1920
    private const val VIDEO_BYTES = 2_000_000L
    private const val VIDEO_HEIGHT = 720

    fun skipImage(bytes: Long, longSide: Int): Boolean = bytes <= IMAGE_BYTES && longSide <= IMAGE_LONG_SIDE

    fun skipVideo(bytes: Long, height: Int): Boolean = bytes <= VIDEO_BYTES && height <= VIDEO_HEIGHT
}
