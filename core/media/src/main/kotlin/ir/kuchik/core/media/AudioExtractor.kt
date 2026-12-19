package ir.kuchik.core.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Transformer
import kotlinx.coroutines.flow.Flow
import java.io.File

@androidx.annotation.OptIn(UnstableApi::class)
class AudioExtractor(
    private val context: Context,
    private val runner: VideoRunner = VideoRunner(),
) {

    fun extract(uri: Uri, out: File, kbps: Int = 128): Flow<Float> {
        val edited = EditedMediaItem.Builder(MediaItem.fromUri(uri))
            .setRemoveVideo(true)
            .build()
        val sequence = EditedMediaItemSequence.Builder(edited).build()
        val composition = Composition.Builder(sequence).build()
        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedAudioEncoderSettings(
                AudioEncoderSettings.Builder().setBitrate(kbps * 1000).build(),
            )
            .build()
        return runner.export(out, composition) { listener ->
            Transformer.Builder(context)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()
        }
    }
}
