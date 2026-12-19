package ir.kuchik.core.media

import android.content.Context
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import ir.kuchik.core.model.VidCodec
import ir.kuchik.core.model.VideoInfo

class VideoProbe(private val context: Context) {

    fun probe(uri: Uri): VideoInfo {
        val retriever = MediaMetadataRetriever()
        val width: Int
        val height: Int
        val rotation: Int
        val durationMs: Long
        val bitrate: Int
        val capturedFps: Float
        val stagedPath = uri.path?.takeIf { uri.scheme == "file" }
        try {
            // A file-scheme URI is opened by path: some OEM resolvers report an unknown
            // length for it, and the retriever then refuses the descriptor.
            if (stagedPath != null) {
                retriever.setDataSource(stagedPath)
            } else {
                retriever.setDataSource(context, uri)
            }
            width = retriever.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
            height = retriever.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
            rotation = retriever.int(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
            durationMs = retriever.long(MediaMetadataRetriever.METADATA_KEY_DURATION)
            bitrate = retriever.int(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            capturedFps = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                ?.toFloatOrNull() ?: 0f
        } finally {
            retriever.release()
        }

        val extractor = MediaExtractor()
        var mime: String? = null
        var fps = capturedFps
        var hdr = false
        var audioTracks = 0
        try {
            if (stagedPath != null) {
                extractor.setDataSource(stagedPath)
            } else {
                extractor.setDataSource(context, uri, null)
            }
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val trackMime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (trackMime.startsWith("audio/")) {
                    audioTracks++
                    continue
                }
                if (!trackMime.startsWith("video/")) continue
                mime = trackMime
                if (fps <= 0f) {
                    fps = runCatching { format.getInteger(MediaFormat.KEY_FRAME_RATE).toFloat() }
                        .recoverCatching { format.getFloat(MediaFormat.KEY_FRAME_RATE) }
                        .getOrDefault(0f)
                }
                hdr = isHdr(format)
            }
        } finally {
            extractor.release()
        }

        val bytes = MediaBytes.of(context, uri)

        return VideoInfo(
            width = width,
            height = height,
            mime = mime,
            bitrate = bitrate,
            fps = if (fps > 0f) fps else 30f,
            durationMs = durationMs,
            rotation = rotation,
            isHdr = hdr,
            audioTracks = audioTracks,
            bytes = bytes,
        )
    }

    private fun isHdr(format: MediaFormat): Boolean {
        val transfer = runCatching {
            format.getInteger(MediaFormat.KEY_COLOR_TRANSFER)
        }.getOrDefault(0)
        return transfer == MediaFormat.COLOR_TRANSFER_ST2084 || transfer == MediaFormat.COLOR_TRANSFER_HLG
    }

    fun supportedCodecs(): Set<VidCodec> {
        val encoders = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
        }.getOrDefault(emptyList())

        fun supported(mime: String): Boolean = encoders.any { info ->
            info.supportedTypes.any { it.equals(mime, ignoreCase = true) } &&
                !info.name.startsWith("OMX.google.")
        }

        return buildSet {
            if (supported(MediaFormat.MIMETYPE_VIDEO_AVC)) add(VidCodec.H264)
            if (supported(MediaFormat.MIMETYPE_VIDEO_HEVC)) add(VidCodec.HEVC)
            if (supported(MediaFormat.MIMETYPE_VIDEO_AV1)) add(VidCodec.AV1)
        }
    }

    fun heightFor(codec: VidCodec, height: Int): Int {
        val encoder = runCatching {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.firstOrNull { info ->
                info.isEncoder && info.supportedTypes.any { it.equals(codec.mime, true) }
            }
        }.getOrNull() ?: return height
        val caps = runCatching {
            encoder.getCapabilitiesForType(codec.mime)
        }.getOrNull() ?: return height
        val maxHeight = caps.videoCapabilities?.supportedHeights?.upper?.coerceAtLeast(240) ?: return height
        return height.coerceAtMost(maxHeight)
    }
}

private fun MediaMetadataRetriever.int(key: Int): Int =
    extractMetadata(key)?.toIntOrNull() ?: 0

private fun MediaMetadataRetriever.long(key: Int): Long =
    extractMetadata(key)?.toLongOrNull() ?: 0L

val VidCodec.mime: String
    get() = when (this) {
        VidCodec.H264 -> MediaFormat.MIMETYPE_VIDEO_AVC
        VidCodec.HEVC -> MediaFormat.MIMETYPE_VIDEO_HEVC
        VidCodec.AV1 -> MediaFormat.MIMETYPE_VIDEO_AV1
    }
