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

@androidx.annotation.OptIn(UnstableApi::class)
object VideoEffects {

    fun video(params: Params.Video): List<Effect> = buildList {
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
        params.height?.let { add(Presentation.createForHeight(it)) }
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

    fun defaultsForHeight(height: Int): Int {
        val pixels = height.toLong() * (height * 16L / 9L)
        return (pixels * 30L * 0.07 / 1000L).toInt().coerceIn(600, 24_000)
    }

    const val DEFAULT_AAC_KBPS = 128
}
