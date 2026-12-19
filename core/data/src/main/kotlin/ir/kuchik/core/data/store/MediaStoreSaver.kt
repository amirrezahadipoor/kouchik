package ir.kuchik.core.data.store

import android.app.PendingIntent
import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

class MediaStoreSaver(private val context: Context) {

    data class Saved(val uri: Uri, val sizeBytes: Long, val mime: String)

    fun save(file: File, displayName: String, mime: String, isVideo: Boolean): Saved {
        require(file.length() > 0) { "empty output" }
        verify(file, isVideo)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveScoped(file, displayName, mime, isVideo)
        } else {
            saveLegacy(file, displayName, mime, isVideo)
        }
    }

    private fun saveScoped(file: File, displayName: String, mime: String, isVideo: Boolean): Saved {
        val resolver = context.contentResolver
        val collection = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
        val relativePath = if (isVideo) {
            "${android.os.Environment.DIRECTORY_MOVIES}/$FOLDER"
        } else {
            "${android.os.Environment.DIRECTORY_PICTURES}/$FOLDER"
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: error("media insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out, BUFFER) }
            } ?: error("cannot open output stream")
            val publish = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            resolver.update(uri, publish, null, null)
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
        return Saved(uri, file.length(), mime)
    }

    fun saveDocument(file: File, displayName: String, mime: String): Saved {
        require(file.length() > 0) { "empty output" }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return saveLegacy(file, displayName, mime, false)
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                "${android.os.Environment.DIRECTORY_DOWNLOADS}/$FOLDER",
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: error("downloads insert failed")
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out, BUFFER) }
            } ?: error("cannot open output stream")
            resolver.update(
                uri,
                ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                null,
                null,
            )
        } catch (error: Throwable) {
            resolver.delete(uri, null, null)
            throw error
        }
        return Saved(uri, file.length(), mime)
    }

    /**
     * Android 8 and 9 have no scoped storage, so the file has to be written to
     * the public Pictures/Movies folder *and* announced to the media database -
     * otherwise it is invisible in the gallery and in Telegram's picker, which is
     * exactly where the user is going next (P0-12). This is why
     * WRITE_EXTERNAL_STORAGE is requested with maxSdkVersion="28".
     *
     * If the permission was denied we still keep the file, in the app folder,
     * and hand out a FileProvider URI: a smaller file out of sight beats failure.
     */
    private fun saveLegacy(file: File, displayName: String, mime: String, isVideo: Boolean): Saved {
        val publicDir = File(
            android.os.Environment.getExternalStoragePublicDirectory(
                if (isVideo) {
                    android.os.Environment.DIRECTORY_MOVIES
                } else {
                    android.os.Environment.DIRECTORY_PICTURES
                },
            ),
            FOLDER,
        )
        val publicTarget = runCatching {
            publicDir.mkdirs()
            val target = uniqueTarget(publicDir, displayName)
            file.inputStream().use { input -> target.outputStream().use { input.copyTo(it, BUFFER) } }
            target
        }.getOrNull()

        if (publicTarget != null) {
            val collection = if (isVideo) {
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DATA, publicTarget.absolutePath)
                put(MediaStore.MediaColumns.DISPLAY_NAME, publicTarget.name)
                put(MediaStore.MediaColumns.MIME_TYPE, mime)
                put(MediaStore.MediaColumns.DATE_ADDED, System.currentTimeMillis() / 1000)
            }
            val uri = runCatching { context.contentResolver.insert(collection, values) }.getOrNull()
            if (uri != null) {
                return Saved(uri, publicTarget.length(), mime)
            }
            // The database insert can fail on locked-down ROMs; a scan still
            // makes the file appear in the gallery.
            android.media.MediaScannerConnection.scanFile(
                context,
                arrayOf(publicTarget.absolutePath),
                arrayOf(mime),
                null,
            )
            return Saved(
                FileProvider.getUriForFile(context, "${context.packageName}.files", publicTarget),
                publicTarget.length(),
                mime,
            )
        }

        val privateDir = File(context.getExternalFilesDir(null) ?: context.filesDir, FOLDER)
            .apply { mkdirs() }
        val target = uniqueTarget(privateDir, displayName)
        file.inputStream().use { input -> target.outputStream().use { input.copyTo(it, BUFFER) } }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", target)
        return Saved(uri, target.length(), mime)
    }

    /** Never overwrite a photo the user already has. */
    private fun uniqueTarget(dir: File, displayName: String): File {
        val base = displayName.substringBeforeLast('.', displayName)
        val ext = displayName.substringAfterLast('.', "")
        var candidate = File(dir, displayName)
        var index = 1
        while (candidate.exists() && index < 1000) {
            val name = if (ext.isEmpty()) "$base-$index" else "$base-$index.$ext"
            candidate = File(dir, name)
            index++
        }
        return candidate
    }

    private fun verify(file: File, isVideo: Boolean) {
        if (isVideo) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(file.absolutePath)
                val duration = retriever
                    .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                require(duration > 0) { "unreadable video" }
            } finally {
                retriever.release()
            }
        } else {
            val options = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            android.graphics.BitmapFactory.decodeFile(file.absolutePath, options)
            require(options.outWidth > 0 && options.outHeight > 0) { "unreadable image" }
        }
    }

    fun writeRequest(uris: List<Uri>): PendingIntent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createWriteRequest(context.contentResolver, uris)
        } else {
            null
        }

    fun deleteRequest(uris: List<Uri>): PendingIntent? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            MediaStore.createDeleteRequest(context.contentResolver, uris)
        } else {
            null
        }

    fun deleteOriginal(uri: Uri): Boolean =
        runCatching { context.contentResolver.delete(uri, null, null) > 0 }.getOrDefault(false)

    companion object {
        const val FOLDER = "Kuchik"
        private const val BUFFER = 64 * 1024
    }
}
