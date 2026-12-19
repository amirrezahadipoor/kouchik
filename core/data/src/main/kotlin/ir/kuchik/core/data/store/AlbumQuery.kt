package ir.kuchik.core.data.store

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import ir.kuchik.core.model.MediaKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AlbumBucket(val id: String, val name: String, val count: Int, val cover: Uri?)

class AlbumQuery(private val context: Context) {

    suspend fun buckets(kind: MediaKind, limit: Int = 40): List<AlbumBucket> = withContext(Dispatchers.IO) {
        val collection = collection(kind)
        val projection = arrayOf(
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns._ID,
        )
        val buckets = LinkedHashMap<String, AlbumBucket>()
        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.MediaColumns.BUCKET_ID} IS NOT NULL",
            null,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val mediaIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            while (cursor.moveToNext() && buckets.size < limit) {
                val id = cursor.getString(idIndex) ?: continue
                val existing = buckets[id]
                val cover = ContentUris.withAppendedId(collection, cursor.getLong(mediaIndex))
                buckets[id] = if (existing == null) {
                    AlbumBucket(
                        id = id,
                        name = cursor.getString(nameIndex) ?: "",
                        count = 1,
                        cover = cover,
                    )
                } else {
                    existing.copy(count = existing.count + 1)
                }
            }
        }
        buckets.values.toList()
    }

    suspend fun items(
        kind: MediaKind,
        bucketId: String?,
        limit: Int = 500,
    ): List<Uri> = withContext(Dispatchers.IO) {
        val collection = collection(kind)
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = bucketId?.let { "${MediaStore.MediaColumns.BUCKET_ID} = ?" }
        val args = bucketId?.let { arrayOf(it) }
        val result = ArrayList<Uri>(limit)
        context.contentResolver.query(
            collection,
            projection,
            selection,
            args,
            "${MediaStore.MediaColumns.DATE_ADDED} DESC",
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            while (cursor.moveToNext() && result.size < limit) {
                result.add(ContentUris.withAppendedId(collection, cursor.getLong(idIndex)))
            }
        }
        result.toList()
    }

    suspend fun itemsSince(kind: MediaKind, sinceMillis: Long, limit: Int = 50): List<Uri> =
        withContext(Dispatchers.IO) {
            val collection = collection(kind)
            val sinceSeconds = sinceMillis / 1000L
            val result = ArrayList<Uri>(limit)
            context.contentResolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DATE_ADDED} > ?",
                arrayOf(sinceSeconds.toString()),
                "${MediaStore.MediaColumns.DATE_ADDED} ASC",
            )?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                while (cursor.moveToNext() && result.size < limit) {
                    result.add(ContentUris.withAppendedId(collection, cursor.getLong(idIndex)))
                }
            }
            result.toList()
        }

    private fun collection(kind: MediaKind): Uri = when (kind) {
        MediaKind.IMAGE -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        MediaKind.VIDEO -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
    }
}
