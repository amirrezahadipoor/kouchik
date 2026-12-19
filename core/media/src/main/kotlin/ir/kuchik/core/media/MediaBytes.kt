package ir.kuchik.core.media

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File

/**
 * One reliable answer to "how big is this file?", for both worlds the app lives in:
 * a `content://` URI from a picker and a plain `file://` inside the inbox.
 *
 * This matters because `ContentResolver.openAssetFileDescriptor` reports an *unknown*
 * length (-1) for file-scheme URIs on several Android versions — trusting it would have
 * turned every "before" size into -1 and quietly broken every savings percentage.
 */
object MediaBytes {

    private const val BUFFER = 64 * 1024

    fun of(context: Context, uri: Uri): Long {
        if (uri.scheme == "file") {
            return uri.path?.let { File(it).length() }?.coerceAtLeast(0L) ?: 0L
        }
        val declared = runCatching {
            context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length }
        }.getOrNull()
        if (declared != null && declared > 0L) return declared

        val projected = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst() && !cursor.isNull(0)) cursor.getLong(0) else null
            }
        }.getOrNull()
        if (projected != null && projected > 0L) return projected

        // Last resort: some providers expose no size at all.
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                var total = 0L
                val buffer = ByteArray(BUFFER)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    total += read
                }
                total
            }
        }.getOrNull() ?: 0L
    }
}
