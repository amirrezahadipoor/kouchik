package ir.kuchik.core.media

import android.net.Uri
import ir.kuchik.core.model.Job
import ir.kuchik.core.model.Params
import ir.kuchik.core.model.VidCodec
import ir.kuchik.core.model.VideoInfo
import kotlinx.coroutines.flow.Flow
import java.io.File

interface VideoEngine {
    suspend fun probe(uri: Uri): VideoInfo
    fun supportedCodecs(): Set<VidCodec>
    suspend fun estimate(info: VideoInfo, params: Params.Video): Long
    suspend fun estimateBySample(uri: Uri, params: Params.Video): Long
    fun compress(job: Job, out: File): Flow<Float>
}

class UnsupportedCodecException(codec: VidCodec) :
    IllegalArgumentException("codec not supported: $codec")
