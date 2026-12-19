package ir.kuchik.core.media

import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class ThermalMonitor(context: Context) {

    private val powerManager = context.getSystemService(PowerManager::class.java)
    private val _status = MutableStateFlow(currentStatus())
    val status: StateFlow<Int> = _status.asStateFlow()

    private val listener: PowerManager.OnThermalStatusChangedListener? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager.OnThermalStatusChangedListener { value -> _status.value = value }
        } else {
            null
        }

    init {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listener?.let { powerManager?.addThermalStatusListener(it) }
        }
    }

    val isSevere: Boolean get() = _status.value >= SEVERE

    val isCritical: Boolean get() = _status.value >= CRITICAL

    fun imageConcurrency(cores: Int): Int = when {
        isCritical -> 0
        isSevere -> 1
        else -> (cores / 2).coerceIn(1, 4)
    }

    fun release() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            listener?.let { powerManager?.removeThermalStatusListener(it) }
        }
    }

    private fun currentStatus(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            powerManager?.currentThermalStatus ?: NONE
        } else {
            NONE
        }

    private companion object {
        val SEVERE = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager.THERMAL_STATUS_SEVERE
        } else {
            4
        }
        val CRITICAL = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            PowerManager.THERMAL_STATUS_CRITICAL
        } else {
            5
        }
        const val NONE = 0
    }
}
