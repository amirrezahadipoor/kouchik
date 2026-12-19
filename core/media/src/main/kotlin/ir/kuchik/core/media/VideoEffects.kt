package ir.kuchik.core.media

import androidx.media3.common.Effect
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Crop
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import ir.kuchik.core.model.AudioMode
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.VideoInfo
import ir.kuchik.core.model.VideoPlan

@androidx.annotation.OptIn(UnstableApi::class)
object VideoEffects {

    /**
     * The resize step is driven by the **short side** (P0-3), and the concrete
     * width/height pair comes from [VideoPlan] so nothing is ever upscaled.
     */
    fun video(params: Params.Video, info: VideoInfo?): List<Effect> = buildList {
        params.crop?.let { rect ->
            add(
                Crop(
                    rect.left * 2f - 1f,
                    rect.right * 2f - 1f,
                    1f - rect.bottom * 2f,
                    1f - rect.top * 2f,
                ),
            )
        }
        val requested = params.height
        if (requested != null && info != null && requested < info.shortSide) {
            // Both dimensions are computed from the source aspect ratio, so a
            // portrait clip keeps its shape instead of being squashed by a
            // height-only resize.
            add(
                Presentation.createForWidthAndHeight(
                    VideoPlan.widthFor(info, requested),
                    VideoPlan.heightFor(info, requested),
                    Presentation.LAYOUT_SCALE_TO_FIT,
                ),
            )
        }
        val rotation = ((params.rotation % 360) + 360) % 360
        if (rotation != 0) {
            add(
                ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(rotation.toFloat())
                    .build(),
            )
        }
        if (params.speed != 1f) add(SpeedChangeEffect(params.speed))
        params.fps?.let { add(FrameDropEffect.createDefaultFrameDropEffect(it.toFloat())) }
    }

    fun audio(params: Params.Video): List<AudioProcessor> = buildList {
        if (params.speed != 1f && params.audio != AudioMode.REMOVE) {
            add(SonicAudioProcessor().apply { setSpeed(params.speed) })
        }
    }

    fun hdrMode(params: Params.Video, info: VideoInfo): Int =
        if (params.hdrToSdr && info.isHdr) {
            Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
        } else {
            Composition.HDR_MODE_KEEP_HDR
        }

    fun audioKbps(mode: AudioMode): Int = when (mode) {
        AudioMode.REMOVE -> 0
        AudioMode.KEEP -> DEFAULT_AAC_KBPS
        else -> mode.kbps
    }

    const val DEFAULT_AAC_KBPS = 128
}
