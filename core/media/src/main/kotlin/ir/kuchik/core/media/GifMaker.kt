package ir.kuchik.core.media

import android.net.Uri
import kotlinx.coroutines.withContext
import java.io.File

class GifMaker(
    private val probe: VideoProbe,
    private val timeline: TimelineFrames,
    private val encoder: GifEncoder = GifEncoder(),
) {

    suspend fun make(
        uri: Uri,
        out: File,
        frameCount: Int = 16,
        delayMs: Int = 120,
        maxWidth: Int = 320,
    ): Int = withContext(MediaPool.video) {
        val info = probe.probe(uri)
        val count = frameCount.coerceIn(2, 40)
        val step = (info.durationMs / count).coerceAtLeast(20L)
        val frames = buildList {
            for (index in 0 until count) {
                timeline.frame(uri, index * step * 1000, maxWidth)?.let(::add)
            }
        }
        require(frames.isNotEmpty()) { "no frames decoded" }
        out.outputStream().buffered().use { encoder.encode(frames, delayMs, maxWidth, it) }
        frames.size
    }
}
