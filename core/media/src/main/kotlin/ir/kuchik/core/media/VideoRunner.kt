package ir.kuchik.core.media

import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
class VideoRunner(private val progressIntervalMs: Long = 200L) {

    fun export(
        out: File,
        composition: Composition,
        build: (Transformer.Listener) -> Transformer,
    ): Flow<Float> = channelFlow {
        val done = CompletableDeferred<Unit>()
        withContext(Dispatchers.Main.immediate) {
            val listener = object : Transformer.Listener {
                override fun onCompleted(
                    composition: Composition,
                    exportResult: ExportResult,
                ) {
                    done.complete(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException,
                ) {
                    done.completeExceptionally(exportException)
                }
            }
            val transformer = build(listener)
            val poller = launch {
                val holder = ProgressHolder()
                while (isActive) {
                    if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                        trySend(holder.progress / 100f)
                    }
                    delay(progressIntervalMs)
                }
            }
            try {
                transformer.start(composition, out.absolutePath)
                done.await()
                trySend(1f)
            } finally {
                poller.cancel()
                transformer.cancel()
            }
        }
        close()
    }
}
