package ir.kuchik.core.model

import android.net.Uri
import androidx.compose.ui.geometry.Rect
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable

@Serializable
enum class ImgFormat { JPEG, WEBP_LOSSY, WEBP_LOSSLESS, PNG, HEIC }

@Serializable
enum class VidCodec { H264, HEVC, AV1 }

@Serializable
enum class ExifPolicy { KEEP_ALL, STRIP_GPS, STRIP_ALL }

@Serializable
enum class AudioMode(val kbps: Int) {
    REMOVE(0),
    KEEP(-1),
    AAC_64(64),
    AAC_96(96),
    AAC_128(128),
    ;

    /**
     * Bitrate that ends up in the container. "KEEP" re-encodes with the default
     * AAC rate, so the estimate has to budget for it - otherwise the estimate
     * undershoots by the whole audio track.
     */
    val encoderKbps: Int get() = if (this == KEEP) DEFAULT_AAC_KBPS else kbps

    companion object {
        const val DEFAULT_AAC_KBPS = 128
    }
}

@Serializable
sealed interface Params {
    val targetBytes: Long?
    val crop: Rect?
    val rotation: Int

    @Serializable
    data class Image(
        val format: ImgFormat = ImgFormat.WEBP_LOSSY,
        val quality: Int = 82,
        val maxSide: Int? = null,
        override val targetBytes: Long? = null,
        val exif: ExifPolicy = ExifPolicy.STRIP_GPS,
        @Serializable(with = RectSerializer::class) override val crop: Rect? = null,
        override val rotation: Int = 0,
        val watermark: WatermarkSpec? = null,
    ) : Params

    @Serializable
    data class Video(
        val codec: VidCodec = VidCodec.H264,
        /** Target **short side** in pixels; null keeps the source resolution. */
        val height: Int? = null,
        val videoKbps: Int? = null,
        override val targetBytes: Long? = null,
        val fps: Int? = null,
        val audio: AudioMode = AudioMode.KEEP,
        @Serializable(with = LongRangeSerializer::class) val trim: LongRange? = null,
        val speed: Float = 1f,
        @Serializable(with = RectSerializer::class) override val crop: Rect? = null,
        override val rotation: Int = 0,
        val hdrToSdr: Boolean = false,
        /** How hard the user wants the file squeezed; drives the derived bitrate. */
        val tier: QualityTier = QualityTier.BALANCED,
    ) : Params
}

enum class JobPriority(val weight: Int) { USER(2), BATCH(1), WATCHED(0) }

enum class MediaKind { IMAGE, VIDEO }

@Serializable
enum class Reason {
    NO_SPACE,
    CORRUPT_FILE,
    UNSUPPORTED_CODEC,
    LOW_MEMORY,
    CANCELLED,
    THERMAL,
    NO_ACCESS,
    UNKNOWN,

    /** Already smaller than we could honestly make it: the original was kept. */
    ALREADY_OPTIMAL,

    /** Animated images drop their animation if re-encoded, so they are kept as they are. */
    ANIMATED,

    /** The encode came out no smaller than the source; the original was kept. */
    NOT_SMALLER,
}

sealed interface JobState {
    data object Queued : JobState
    data class Running(val p: Float) : JobState
    data class Done(val out: Uri, val before: Long, val after: Long, val ms: Long) : JobState
    data class Failed(val reason: Reason) : JobState

    /**
     * Nothing was written on purpose: the original file is the best answer.
     * It is not a failure - it must never be shown in an error colour.
     */
    data class Skipped(val bytes: Long, val reason: Reason) : JobState
}

data class Job(
    val id: Long,
    val uri: Uri,
    val params: Params,
    val state: JobState = JobState.Queued,
    val priority: Int = JobPriority.USER.weight,
)

data class ResultSummary(
    val count: Int = 0,
    val failures: Int = 0,
    /** Files we deliberately left untouched because they were already optimal. */
    val kept: Int = 0,
    val beforeBytes: Long = 0,
    val afterBytes: Long = 0,
    val durationMs: Long = 0,
)

data class JobResult(
    val jobs: ImmutableList<Job> = persistentListOf(),
) {
    val before: Long get() = jobs.sumOf { (it.state as? JobState.Done)?.before ?: 0L }
    val after: Long get() = jobs.sumOf { (it.state as? JobState.Done)?.after ?: 0L }
    val savedPercent: Int get() = if (before <= 0) 0 else ((before - after) * 100 / before).toInt()
}
