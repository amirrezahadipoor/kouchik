package ir.kuchik.core.data

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.app.NotificationManagerCompat
import ir.kuchik.core.model.Numbers
import java.util.Locale

class ExportNotifications(context: Context) {

    private val context: Context = context.applicationContext
    private val manager = context.getSystemService(NotificationManager::class.java)

    /** Notifications are built outside the Compose locale override, so the worker
     *  hands over the in-app language and digit preference once per run. */
    @Volatile
    private var localized: Context = this.context

    @Volatile
    private var persianDigits: Boolean = false

    private val lc: Context get() = localized

    fun applySettings(languageTag: String?, persianDigits: Boolean) {
        this.persianDigits = persianDigits
        localized = if (languageTag.isNullOrBlank()) {
            context
        } else {
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(Locale.forLanguageTag(languageTag))
            context.createConfigurationContext(configuration)
        }
    }

    private fun num(value: String): String =
        if (persianDigits) Numbers.toPersian(value) else value

    private fun digits(value: Long): String = num(value.toString())

    private fun canNotify(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED

    fun ensureChannels() {
        val progress = NotificationChannel(
            CHANNEL_PROGRESS,
            lc.getString(R.string.channel_progress),
            NotificationManager.IMPORTANCE_LOW,
        ).apply { setShowBadge(false) }
        val done = NotificationChannel(
            CHANNEL_DONE,
            lc.getString(R.string.channel_done),
            NotificationManager.IMPORTANCE_DEFAULT,
        )
        manager?.createNotificationChannels(listOf(progress, done))
    }

    fun progress(
        title: String,
        progress: Float?,
        etaMs: Long?,
        cancelIntent: PendingIntent?,
        openIntent: PendingIntent?,
    ): Notification {
        val builder = NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setOngoing(true)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
        if (progress != null) {
            builder.setProgress(1000, (progress * 1000).toInt(), false)
            val eta = etaMs?.let { lc.getString(R.string.eta, formatDuration(it)) }
                ?: lc.getString(R.string.exporting)
            builder.setContentText(eta)
        } else {
            builder.setProgress(0, 0, true)
            builder.setContentText(lc.getString(R.string.exporting))
        }
        cancelIntent?.let {
            builder.addAction(R.drawable.ic_notification, lc.getString(R.string.action_cancel), it)
        }
        openIntent?.let { builder.setContentIntent(it) }
        return builder.build()
    }

    fun paused(title: String): Notification =
        NotificationCompat.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(lc.getString(R.string.paused_thermal))
            .setOngoing(true)
            .setSilent(true)
            .build()

    fun completed(title: String, text: String, shareIntent: PendingIntent?, openIntent: PendingIntent?) {
        if (!canNotify()) return
        val builder = NotificationCompat.Builder(context, CHANNEL_DONE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setAutoCancel(true)
        shareIntent?.let {
            builder.addAction(R.drawable.ic_notification, lc.getString(R.string.action_share), it)
        }
        openIntent?.let {
            builder.addAction(R.drawable.ic_notification, lc.getString(R.string.action_view), it)
            builder.setContentIntent(it)
        }
        NotificationManagerCompat.from(context).notify(DONE_ID, builder.build())
    }

    /** «کاری لازم نبود» - a calm, non-alarming note, never an error. */
    fun keptOriginalTitle(text: String) {
        clearProgress()
        if (!canNotify()) return
        NotificationManagerCompat.from(context).notify(
            DONE_ID,
            NotificationCompat.Builder(context, CHANNEL_DONE)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(text)
                .setContentText(lc.getString(R.string.kept_original_text))
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build(),
        )
    }

    fun clearProgress() = NotificationManagerCompat.from(context).cancel(PROGRESS_ID)

    fun shareIntent(uri: Uri, mime: String): PendingIntent? {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return PendingIntent.getActivity(
            context,
            1,
            Intent.createChooser(intent, null),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun viewIntent(uri: Uri, mime: String): PendingIntent? {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return PendingIntent.getActivity(
            context,
            2,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    fun cancelIntent(workName: String): PendingIntent {
        val intent = Intent(context, CancelExportReceiver::class.java).apply {
            action = CancelExportReceiver.ACTION_CANCEL
            putExtra(CancelExportReceiver.EXTRA_WORK_NAME, workName)
        }
        return PendingIntent.getBroadcast(
            context,
            3,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }

    private fun formatDuration(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        val minutes = totalSeconds / 60
        val seconds = totalSeconds % 60
        return if (minutes > 0) {
            lc.getString(R.string.eta_minutes, digits(minutes), digits(seconds))
        } else {
            lc.getString(R.string.eta_seconds, digits(seconds))
        }
    }

    /** "۱۲ مگابایت کم شد"; kilobytes for tiny wins — never "0 MB".
     *  Decimal units (1000) to stay consistent with [ir.kuchik.core.model.Format.bytes]. */
    fun sizeSavedText(bytes: Long): String {
        val megabytes = bytes / 1_000_000
        return if (megabytes >= 1) {
            lc.getString(R.string.export_done_text, digits(megabytes))
        } else {
            lc.getString(R.string.export_done_text_kb, digits((bytes / 1_000).coerceAtLeast(1)))
        }
    }

    companion object {
        const val CHANNEL_PROGRESS = "export_progress"
        const val CHANNEL_DONE = "export_done"
        const val PROGRESS_ID = 1001
        const val DONE_ID = 1002
    }
}
