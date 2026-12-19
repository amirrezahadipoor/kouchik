package ir.kuchik.core.media

import android.content.Context
import android.media.MediaCodecInfo
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import ir.kuchik.core.model.AudioMode
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.VidCodec
import ir.kuchik.core.model.VideoInfo
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.withContext
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
class VideoEngineImpl(
    private val context: Context,
    private val runner: VideoRunner = VideoRunner(),
    private val retryOnOvershoot: Boolean = true,
) : VideoEngine {

    private val probe = VideoProbe(context)

    override suspend fun probe(uri: Uri): VideoInfo = withContext(MediaPool.video) {
        probe.probe(uri)
    }

    override fun supportedCodecs(): Set<VidCodec> = probe.supportedCodecs()

    override suspend fun estimate(info: VideoInfo, params: Params.Video): Long =
        withContext(MediaPool.video) {
            val durationSec = outputDurationSec(info, params)
            val audioKbps = VideoEffects.audioKbps(params.audio)
            val videoKbps = resolveVideoKbps(info, params)
            (((videoKbps + audioKbps) * 1000.0 / 8.0) * durationSec * CONTAINER_MARGIN).toLong()
        }

    override suspend fun estimateBySample(uri: Uri, params: Params.Video): Long {
        val info = withContext(MediaPool.video) { probe.probe(uri) }
        val sampleMs = 3_000L
        val startMs = ((info.durationMs - sampleMs) / 2).coerceAtLeast(0L)
        val endMs = (startMs + sampleMs).coerceAtMost(info.durationMs)
        if (endMs - startMs < 500) return estimate(info, params)
        val sampleParams = params.copy(trim = startMs..endMs, targetBytes = null)
        val sampleFile = File.createTempFile("kuchik_est_", ".mp4", context.cacheDir)
        return try {
            compress(Job(id = -1, uri = uri, params = sampleParams), sampleFile).collect { }
            val bytesPerMs = sampleFile.length().toDouble() / (endMs - startMs)
            (bytesPerMs * outputDurationSec(info, params) * 1000).toLong()
        } finally {
            sampleFile.delete()
        }
    }

    override fun compress(job: Job, out: File): Flow<Float> = channelFlow {
        val params = job.params as? Params.Video
            ?: throw IllegalArgumentException("job is not a video job")
        val info = withContext(MediaPool.video) { probe.probe(job.uri) }
        if (params.codec !in probe.supportedCodecs()) throw UnsupportedCodecException(params.codec)

        var kbps = resolveVideoKbps(info, params)
        var attempt = 0
        var preferVbr = false
        while (true) {
            if (out.exists()) out.delete()
            val composition = buildComposition(job.uri, params, info)
            try {
                runner.export(
                    out = out,
                    composition = composition,
                    build = { listener ->
                        Transformer.Builder(context)
                            .setVideoMimeType(params.codec.mime)
                            .addListener(listener)
                            .setEncoderFactory(encoderFactory(params, kbps, preferVbr))
                            .build()
                    },
                ).collect { progress -> send(progress) }
            } catch (error: Throwable) {
                // Some encoders reject CBR; retry the same settings once in VBR mode.
                val cbr = params.videoKbps != null && !preferVbr
                if (!cbr || error is kotlinx.coroutines.CancellationException) throw error
                preferVbr = true
                continue
            }

            val target = params.targetBytes
            val overshoot = target != null && out.length() > target
            if (!overshoot || !retryOnOvershoot || attempt >= MAX_RETRY) break
            kbps = (kbps * 0.9f).toInt().coerceAtLeast(MIN_KBPS)
            attempt++
        }
        send(1f)
    }

    private fun encoderFactory(
        params: Params.Video,
        kbps: Int,
        forceVbr: Boolean = false,
    ): DefaultEncoderFactory {
        val fixedBitrate = params.videoKbps != null && !forceVbr
        val videoSettings = VideoEncoderSettings.Builder()
            .setBitrate(kbps.coerceAtLeast(MIN_KBPS) * 1000)
            .setBitrateMode(
                if (fixedBitrate) {
                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
                } else {
                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_VBR
                },
            )
            .build()
        val builder = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(videoSettings)
            .setEnableFallback(false)
        if (params.audio != AudioMode.REMOVE && params.audio != AudioMode.KEEP) {
            builder.setRequestedAudioEncoderSettings(
                AudioEncoderSettings.Builder()
                    .setBitrate(params.audio.kbps * 1000)
                    .build(),
            )
        }
        return builder.build()
    }

    private fun buildComposition(
        uri: Uri,
        params: Params.Video,
        info: VideoInfo,
    ): Composition {
        val clipping = MediaItem.ClippingConfiguration.Builder().apply {
            params.trim?.let {
                setStartPositionMs(it.first)
                setEndPositionMs(it.last)
            }
        }.build()
        val mediaItem = MediaItem.Builder()
            .setUri(uri)
            .setClippingConfiguration(clipping)
            .build()
        val edited = EditedMediaItem.Builder(mediaItem)
            .setEffects(Effects(VideoEffects.audio(params), VideoEffects.video(params)))
            .setRemoveAudio(params.audio == AudioMode.REMOVE)
            .apply { params.fps?.let { setFrameRate(it) } }
            .build()
        val sequence = EditedMediaItemSequence.Builder(edited).build()
        return Composition.Builder(sequence)
            .setHdrMode(VideoEffects.hdrMode(params, info))
            .build()
    }

    private fun resolveVideoKbps(info: VideoInfo, params: Params.Video): Int {
        val audioKbps = VideoEffects.audioKbps(params.audio)
        val durationSec = outputDurationSec(info, params).coerceAtLeast(0.1)
        val target = params.targetBytes
        val fixed = params.videoKbps
        return when {
            target != null -> {
                val totalKbps = target * 8L * 0.96 / durationSec / 1000.0
                (totalKbps - audioKbps).toInt().coerceAtLeast(MIN_KBPS)
            }

            fixed != null -> fixed.coerceAtLeast(MIN_KBPS)
            else -> VideoEffects.defaultsForHeight(params.height ?: info.height)
        }
    }

    private fun outputDurationSec(info: VideoInfo, params: Params.Video): Double {
        val trimmed = params.trim?.let { (it.last - it.first).coerceAtLeast(1L) } ?: info.durationMs
        val speed = if (params.speed > 0f) params.speed else 1f
        return (trimmed / 1000.0) / speed
    }

    private companion object {
        const val MIN_KBPS = 80
        const val MAX_RETRY = 1
        const val CONTAINER_MARGIN = 1.04
    }
}
