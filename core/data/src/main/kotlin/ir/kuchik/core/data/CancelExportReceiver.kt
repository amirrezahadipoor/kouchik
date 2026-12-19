package ir.kuchik.core.data

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.WorkManager

class CancelExportReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_CANCEL) return
        val name = intent.getStringExtra(EXTRA_WORK_NAME) ?: return
        WorkManager.getInstance(context).cancelWorkById(java.util.UUID.fromString(name))
    }

    companion object {
        const val ACTION_CANCEL = "ir.kuchik.core.data.CANCEL_EXPORT"
        const val EXTRA_WORK_NAME = "work_name"
    }
}
