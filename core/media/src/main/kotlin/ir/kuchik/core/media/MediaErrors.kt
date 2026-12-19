package ir.kuchik.core.media

import android.os.Build
import android.os.Environment
import android.os.StatFs
import androidx.media3.transformer.ExportException
import ir.kuchik.core.model.Reason
import java.io.IOException

fun Throwable.toReason(): Reason = when (this) {
    // A picker grant can vanish when the process is gone: that is not a broken file.
    is SecurityException -> Reason.NO_ACCESS
    is java.io.FileNotFoundException -> Reason.NO_ACCESS
    is UnsupportedCodecException -> Reason.UNSUPPORTED_CODEC
    is ExportException -> when (errorCode) {
        ExportException.ERROR_CODE_DECODER_INIT_FAILED,
        ExportException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        ExportException.ERROR_CODE_ENCODER_INIT_FAILED,
        ExportException.ERROR_CODE_ENCODING_FORMAT_UNSUPPORTED,
        -> Reason.UNSUPPORTED_CODEC

        ExportException.ERROR_CODE_IO_FILE_NOT_FOUND,
        ExportException.ERROR_CODE_IO_NO_PERMISSION,
        -> Reason.NO_ACCESS

        ExportException.ERROR_CODE_DECODING_FAILED,
        ExportException.ERROR_CODE_MUXING_FAILED,
        -> Reason.CORRUPT_FILE

        else -> Reason.UNKNOWN
    }

    is OutOfMemoryError -> Reason.LOW_MEMORY
    is IOException -> Reason.CORRUPT_FILE
    else -> Reason.UNKNOWN
}

fun hasRoomFor(requiredBytes: Long): Boolean {
    val stat = StatFs(Environment.getDataDirectory().absolutePath)
    val free = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        stat.availableBytes
    } else {
        stat.availableBlocksLong * stat.blockSizeLong
    }
    return free > requiredBytes * 2
}

fun normalizeCrop(rect: androidx.compose.ui.geometry.Rect?): androidx.compose.ui.geometry.Rect? {
    if (rect == null) return null
    val minSpan = 0.02f
    val left = rect.left.coerceIn(0f, 1f - minSpan)
    val top = rect.top.coerceIn(0f, 1f - minSpan)
    val right = rect.right.coerceIn(left + minSpan, 1f)
    val bottom = rect.bottom.coerceIn(top + minSpan, 1f)
    return androidx.compose.ui.geometry.Rect(left, top, right, bottom)
}
