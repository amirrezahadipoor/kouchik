package ir.kuchik.core.model

data class VideoInfo(
    val width: Int,
    val height: Int,
    val mime: String?,
    val bitrate: Int,
    val fps: Float,
    val durationMs: Long,
    val rotation: Int,
    val isHdr: Boolean,
    val audioTracks: Int,
    val bytes: Long,
) {
    val aspect: Float get() = if (height == 0) 1f else width.toFloat() / height
    val shortSide: Int get() = minOf(width, height).coerceAtLeast(1)
    val longSide: Int get() = maxOf(width, height).coerceAtLeast(1)
    val durationSec: Double get() = durationMs / 1000.0
    val isPortrait: Boolean get() = height > width
}
