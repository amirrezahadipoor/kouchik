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
    val durationSec: Double get() = durationMs / 1000.0
}
