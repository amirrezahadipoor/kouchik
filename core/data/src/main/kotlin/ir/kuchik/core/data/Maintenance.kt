package ir.kuchik.core.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object Maintenance {

    private const val CACHE_TTL_MS = 24L * 60 * 60 * 1000
    private const val HISTORY_TTL_MS = 30L * 24 * 60 * 60 * 1000

    suspend fun tidy(context: Context, repo: JobRepository) {
        withContext(Dispatchers.IO) {
            val cutoff = System.currentTimeMillis() - CACHE_TTL_MS
            listOfNotNull(context.cacheDir, context.externalCacheDir).forEach { dir ->
                dir.listFiles()?.forEach { file -> sweep(file, cutoff) }
            }
        }
        repo.purgeOlderThan(HISTORY_TTL_MS)
        // Staged sources outlive a single run on purpose (before/after comparison),
        // so they are cleaned by age, never by the volatile cache sweep.
        val live = runCatching { repo.liveUris() }.getOrDefault(emptyList())
        Inbox.sweep(context, keep = live.toSet())
        Unit
    }

    private fun sweep(file: File, cutoff: Long) {
        if (!file.name.startsWith(PREFIX)) return
        if (file.isDirectory) {
            file.listFiles()?.forEach { child -> sweep(child, cutoff) }
            if (file.list()?.isEmpty() == true) file.delete()
        } else if (file.lastModified() < cutoff) {
            file.delete()
        }
    }

    private const val PREFIX = "kuchik"
}
