package ir.kuchik.core.model

data class ImageInfo(
    val width: Int,
    val height: Int,
    val mime: String?,
    val bytes: Long,
    val orientation: Int,
    val hasGps: Boolean,
) {
    val megapixels: Float get() = width.toLong().times(height.toLong()) / 1_000_000f
    val longSide: Int get() = maxOf(width, height)
    val isHuge: Boolean get() = megapixels > 64f
    val aspect: Float get() = if (height == 0) 1f else width.toFloat() / height
}

enum class SuggestionReason { GRAPHIC, PHOTO }

data class ImageSuggestion(
    val format: ImgFormat,
    val quality: Int,
    val reason: SuggestionReason,
) {
    val lossless: Boolean get() = format == ImgFormat.WEBP_LOSSLESS || format == ImgFormat.PNG
}

enum class CropRatio(val value: Float?) {
    FREE(null),
    SQUARE(1f),
    R4_3(4f / 3f),
    R16_9(16f / 9f),
}

object ResizePreset {
    const val FHD = 1920
    const val K2 = 2048
    const val K4 = 3840
}
