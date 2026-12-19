package ir.kuchik.core.model

import java.util.Locale

object Format {

    fun bytes(value: Long): String {
        // Clamp first: a negative delta must never surface as "-5 B".
        val v = value.coerceAtLeast(0L)
        // Roll up a little early so 999_700 bytes reads "1.0 MB", not "1000 KB".
        return when {
            v >= 995_000_000L -> String.format(Locale.US, "%.2f GB", v / 1_000_000_000.0)
            v >= 995_000L -> String.format(Locale.US, "%.1f MB", v / 1_000_000.0)
            v >= 995L -> String.format(Locale.US, "%.0f KB", v / 1_000.0)
            else -> "$v B"
        }
    }

    fun savedPercent(before: Long, after: Long): Int =
        if (before <= 0L) 0 else (((before - after).coerceAtLeast(0L)) * 100 / before).toInt()

    fun duration(millis: Long): String {
        val ms = millis.coerceAtLeast(0L)
        return when {
            ms >= 3_600_000 -> String.format(
                Locale.US,
                "%d:%02d:%02d",
                ms / 3_600_000,
                (ms % 3_600_000) / 60_000,
                (ms % 60_000) / 1000,
            )

            ms >= 60_000 -> String.format(Locale.US, "%d:%02d", ms / 60_000, (ms % 60_000) / 1000)
            ms >= 1_000 -> String.format(Locale.US, "%.1fs", ms / 1000.0)
            else -> "${ms}ms"
        }
    }
}
