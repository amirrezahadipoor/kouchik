package ir.kuchik.design

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback

@Stable
class KuchikHaptics(private val haptics: HapticFeedback) {

    private val frequent: HapticFeedbackType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackType.SegmentFrequentTick
        } else {
            HapticFeedbackType.TextHandleMove
        }

    private val segmentType: HapticFeedbackType =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackType.SegmentTick
        } else {
            HapticFeedbackType.KeyboardTap
        }

    fun tick() = haptics.performHapticFeedback(frequent)

    fun segment() = haptics.performHapticFeedback(segmentType)

    fun confirm() = haptics.performHapticFeedback(HapticFeedbackType.Confirm)

    fun press() = haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
}

val LocalHaptics = staticCompositionLocalOf<KuchikHaptics> {
    error("KuchikHaptics not provided")
}

@Composable
fun rememberKuchikHaptics(): KuchikHaptics {
    val feedback = LocalHapticFeedback.current
    return remember(feedback) { KuchikHaptics(feedback) }
}
