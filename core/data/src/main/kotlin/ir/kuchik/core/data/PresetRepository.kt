package ir.kuchik.core.data

import ir.kuchik.core.data.db.PresetDao
import ir.kuchik.core.data.db.PresetEntity
import ir.kuchik.core.model.CustomPreset
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.PresetExport
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json

class PresetRepository(
    private val dao: PresetDao,
    private val json: Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        classDiscriminator = "type"
    },
) {

    fun observe(): Flow<List<CustomPreset>> = dao.observeAll().map { list -> list.mapNotNull(::toModel) }

    suspend fun save(preset: CustomPreset): Long = dao.insert(
        PresetEntity(
            name = preset.name,
            imageJson = preset.image?.let { json.encodeToString(Params.Image.serializer(), it) },
            videoJson = preset.video?.let { json.encodeToString(Params.Video.serializer(), it) },
            createdAt = if (preset.createdAt > 0) preset.createdAt else System.currentTimeMillis(),
        ),
    )

    suspend fun delete(id: Long) = dao.delete(id)

    suspend fun exportJson(): String {
        val content = PresetExport(presets = dao.all().mapNotNull(::toModel))
        return json.encodeToString(PresetExport.serializer(), content)
    }

    suspend fun importJson(raw: String): Int {
        val parsed = runCatching { json.decodeFromString(PresetExport.serializer(), raw) }.getOrNull()
            ?: return 0
        val safe = parsed.presets
            .filter { it.name.isNotBlank() && (it.image != null || it.video != null) }
            .map { it.copy(id = 0, image = it.image?.sanitized(), video = it.video?.sanitized()) }
        safe.forEach { save(it) }
        return safe.size
    }

    /** Pasted JSON is untrusted: clamp everything that reaches a codec. */
    private fun Params.Image.sanitized(): Params.Image = copy(
        quality = quality.coerceIn(1, 100),
        maxSide = maxSide?.coerceIn(64, 16_384),
        rotation = ((rotation % 360) + 360) % 360,
    )

    private fun Params.Video.sanitized(): Params.Video = copy(
        height = height?.coerceIn(144, 4_320),
        videoKbps = videoKbps?.coerceIn(80, 100_000),
        fps = fps?.coerceIn(1, 120),
        speed = if (speed.isFinite() && speed > 0f) speed.coerceIn(0.25f, 4f) else 1f,
        rotation = ((rotation % 360) + 360) % 360,
        trim = trim?.takeIf { it.first >= 0L && it.last > it.first },
    )

    private fun toModel(entity: PresetEntity): CustomPreset? {
        val image = entity.imageJson?.let {
            runCatching { json.decodeFromString(Params.Image.serializer(), it) }.getOrNull()
        }
        val video = entity.videoJson?.let {
            runCatching { json.decodeFromString(Params.Video.serializer(), it) }.getOrNull()
        }
        if (image == null && video == null) return null
        return CustomPreset(
            id = entity.id,
            name = entity.name,
            image = image,
            video = video,
            createdAt = entity.createdAt,
        )
    }
}
