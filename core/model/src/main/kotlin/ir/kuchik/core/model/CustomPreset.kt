package ir.kuchik.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class Corner { TOP_START, TOP_END, BOTTOM_START, BOTTOM_END }

@Serializable
data class WatermarkSpec(
    val text: String = "",
    val corner: Corner = Corner.BOTTOM_END,
    val opacity: Float = 0.55f,
    val scale: Float = 0.06f,
) {
    val usable: Boolean get() = text.isNotBlank()
}

@Serializable
data class CustomPreset(
    val id: Long = 0,
    val name: String,
    val image: Params.Image? = null,
    val video: Params.Video? = null,
    val createdAt: Long = 0,
)

@Serializable
data class PresetExport(val version: Int = 1, val presets: List<CustomPreset> = emptyList())

data class SpaceStats(
    val count: Int = 0,
    val beforeBytes: Long = 0,
    val afterBytes: Long = 0,
) {
    val savedBytes: Long get() = (beforeBytes - afterBytes).coerceAtLeast(0L)
    val percent: Int get() = if (beforeBytes <= 0L) 0 else (savedBytes * 100 / beforeBytes).toInt()
}
