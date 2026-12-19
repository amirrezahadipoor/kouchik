package ir.kuchik.core.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import kotlinx.coroutines.withContext

class TimelineFrames(
    private val context: Context,
    maxBytes: Int = (Runtime.getRuntime().maxMemory() / 8).toInt(),
) {

    private val cache = object : LruCache<String, android.graphics.Bitmap>(maxBytes) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap): Int = value.byteCount
    }

    private var retriever: MediaMetadataRetriever? = null
    private var boundUri: Uri? = null
    private var boundHeight: Int = 9

    suspend fun frame(uri: Uri, timeUs: Long, width: Int = 320) = withContext(MediaPool.video) {
        val key = "$uri@${timeUs / 1_000_000}"
        cache.get(key) ?: run {
            val bitmap = runCatching {
                val retriever = retriever(uri)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    // Scale by the real aspect ratio; a fixed 16:9 squashed portrait clips.
                    val scaledHeight = (width.toLong() * boundHeight / 16L).toInt().coerceAtLeast(2)
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        width,
                        scaledHeight,
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
            }.getOrNull()
            bitmap?.also { cache.put(key, it) }
        }
    }

    @Synchronized
    private fun retriever(uri: Uri): MediaMetadataRetriever {
        if (boundUri != uri || retriever == null) {
            retriever?.release()
            val fresh = MediaMetadataRetriever().apply {
                val path = uri.path?.takeIf { uri.scheme == "file" }
                if (path != null) setDataSource(path) else setDataSource(context, uri)
            }
            retriever = fresh
            boundUri = uri
            boundHeight = runCatching {
                val encodedWidth = fresh.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 16
                val encodedHeight = fresh.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 9
                val rotation = fresh.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull() ?: 0
                // Frames come back already rotated, so the displayed box is swapped for 90/270.
                val swap = rotation == 90 || rotation == 270
                val shownWidth = if (swap) encodedHeight else encodedWidth
                val shownHeight = if (swap) encodedWidth else encodedHeight
                if (shownWidth > 0 && shownHeight > 0) {
                    (shownHeight * 16 / shownWidth).coerceIn(2, 4096)
                } else {
                    9
                }
            }.getOrDefault(9)
        }
        return requireNotNull(retriever)
    }

    @Synchronized
    fun release() {
        retriever?.release()
        retriever = null
        boundUri = null
        cache.evictAll()
    }
}
