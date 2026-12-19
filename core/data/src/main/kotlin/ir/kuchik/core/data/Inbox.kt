package ir.kuchik.core.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import ir.kuchik.core.media.hasRoomFor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/**
 * Photo Picker (and every other document picker) hands out a *transient* read grant:
 * it lives as long as the process that received it. A queue that survives a process
 * death — or a WorkManager job that starts after one — would then open a URI it is no
 * longer allowed to read.
 *
 * [Inbox] removes that whole class of failure by copying the picked file into private
 * storage while the grant is still alive. From that moment the job reads a plain file
 * and nothing else can revoke it.
 *
 * The copy keeps the **original file name** (inside a per-job folder, which supplies
 * uniqueness) because output naming, MIME sniffing and the before/after preview all
 * derive from it. Staging is deliberately conservative: if the size is unknown, if the
 * file is bigger than [MAX_STAGE_BYTES], or if the disk cannot hold a second copy plus
 * headroom, the original URI is returned unchanged — the app then behaves exactly as it
 * did before, and a lost grant is reported honestly as
 * [ir.kuchik.core.model.Reason.NO_ACCESS] instead of "the file is damaged".
 */
object Inbox {

    private const val DIR = "inbox"

    /** Above this size a second copy costs more than the rare failure it prevents. */
    private const val MAX_STAGE_BYTES = 1_500L * 1024 * 1024

    /** Staged sources are kept this long so the before/after comparison still works. */
    private const val TTL_MS = 48L * 60 * 60 * 1000

    /** A copy that never finished is garbage after an hour. */
    private const val TMP_TTL_MS = 60L * 60 * 1000

    private const val BUFFER = 128 * 1024
    private const val PART = ".part"

    fun dir(context: Context): File = File(context.filesDir, DIR).apply { if (!exists()) mkdirs() }

    fun isStaged(context: Context, uri: Uri): Boolean =
        uri.scheme == "file" && uri.path?.startsWith(dir(context).absolutePath) == true

    /**
     * Returns a `file://` URI inside the inbox, or [original] when staging is unsafe,
     * unnecessary or impossible. Never throws: a failed copy must not lose the pick.
     */
    suspend fun stage(context: Context, original: Uri): Uri = withContext(Dispatchers.IO) {
        if (original.scheme != "content") return@withContext original
        val declared = declaredSize(context, original)
        if (declared != null && (declared <= 0L || declared > MAX_STAGE_BYTES)) {
            return@withContext original
        }
        if (declared != null && !hasRoomFor(declared)) return@withContext original

        val folder = File(dir(context), "job_${UUID.randomUUID()}").apply { mkdirs() }
        val tmp = File(folder, PART)
        val target = File(folder, safeName(context, original))
        try {
            val copied = context.contentResolver.openInputStream(original).use { input ->
                if (input == null) {
                    folder.delete()
                    return@withContext original
                }
                tmp.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER)
                    var total = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        // A stream without a declared size must not fill the disk.
                        if (total > MAX_STAGE_BYTES) {
                            tmp.delete()
                            folder.delete()
                            return@withContext original
                        }
                        output.write(buffer, 0, read)
                    }
                    total
                }
            }
            if (copied <= 0L || !tmp.renameTo(target)) {
                tmp.delete()
                folder.delete()
                return@withContext original
            }
            Uri.fromFile(target)
        } catch (cancelled: CancellationException) {
            tmp.delete()
            folder.delete()
            throw cancelled
        } catch (_: Throwable) {
            tmp.delete()
            folder.delete()
            original
        }
    }

    /**
     * Drops staged sources that no live job references and that are older than [TTL_MS],
     * then trims to the newest [MAX_STAGE_BYTES] of them. Never touches a file a queued
     * or running job still needs.
     */
    suspend fun sweep(context: Context, keep: Set<String>) = withContext(Dispatchers.IO) {
        val root = dir(context)
        val cutoff = System.currentTimeMillis() - TTL_MS
        val tmpCutoff = System.currentTimeMillis() - TMP_TTL_MS
        val folders = root.listFiles()?.filter { it.isDirectory }.orEmpty()

        folders.forEach { folder ->
            folder.listFiles()?.forEach { file ->
                val referenced = keep.contains(file.absolutePath) ||
                    keep.contains(Uri.fromFile(file).toString())
                if (referenced) return@forEach
                val expired = if (file.name == PART) {
                    file.lastModified() < tmpCutoff
                } else {
                    file.lastModified() < cutoff
                }
                if (expired) file.delete()
            }
            if (folder.listFiles().isNullOrEmpty()) folder.delete()
        }

        var total = folders.sumOf { folder -> folder.listFiles().orEmpty().sumOf { it.length() } }
        folders.sortedBy { it.lastModified() }.forEach { folder ->
            if (total <= MAX_STAGE_BYTES) return@forEach
            val freed = folder.listFiles().orEmpty().sumOf { file -> if (file.delete()) file.length() else 0L }
            total -= freed
            if (folder.listFiles().isNullOrEmpty()) folder.delete()
        }
        Unit
    }

    private fun safeName(context: Context, uri: Uri): String {
        val queried = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()
        val raw = queried?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment.orEmpty()
        val cleaned = raw.substringAfterLast('/').replace(Regex("[^\\p{L}\\p{N}._-]"), "_").trim('_', '.')
        return cleaned.take(96).ifBlank { "kuchik.bin" }
    }

    private fun declaredSize(context: Context, uri: Uri): Long? = runCatching {
        context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
            descriptor.length.takeIf { it > 0L }
        }
    }.getOrNull()
}
