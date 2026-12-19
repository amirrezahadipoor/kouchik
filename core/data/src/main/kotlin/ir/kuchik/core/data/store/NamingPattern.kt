package ir.kuchik.core.data.store

import android.net.Uri
import android.provider.OpenableColumns
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NamingContext(
    val originalName: String,
    val index: Int,
    val preset: String,
    val timestamp: Long = System.currentTimeMillis(),
)

object NamingPattern {

    const val DEFAULT = "{name}_{preset}"

    fun baseName(context: android.content.Context, uri: Uri): String {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        val name = runCatching {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull() ?: uri.lastPathSegment.orEmpty()
        return name.substringBeforeLast('.').ifBlank { "kuchik" }
    }

    fun format(pattern: String, context: NamingContext, extension: String): String {
        val date = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(context.timestamp))
        val resolved = pattern
            .replace("{name}", context.originalName)
            .replace("{date}", date)
            .replace("{index}", (context.index + 1).toString())
            .replace("{preset}", context.preset)
            .ifBlank { context.originalName }
        val sanitized = resolved.replace(Regex("[^\\p{L}\\p{N}._-]"), "_").trim('_', '.')
        val safe = sanitized.ifBlank { "kuchik" }.take(96)
        return if (safe.endsWith(".$extension", ignoreCase = true)) safe else "$safe.$extension"
    }
}
