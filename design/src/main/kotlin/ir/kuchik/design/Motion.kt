package ir.kuchik.design

import android.content.Context
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

object Motion {
    val spatialFast = spring<Float>(dampingRatio = 0.9f, stiffness = 1400f)
    val spatialDefault = spring<Float>(dampingRatio = 0.9f, stiffness = 700f)
    val spatialSlow = spring<Float>(dampingRatio = 0.9f, stiffness = 300f)
    val effectsFast = spring<Float>(dampingRatio = 1f, stiffness = 3800f)
    val effectsDefault = spring<Float>(dampingRatio = 1f, stiffness = 1600f)
    val spatialFastDp = spring<Dp>(dampingRatio = 0.9f, stiffness = 1400f)
    val spatialDefaultDp = spring<Dp>(dampingRatio = 0.9f, stiffness = 700f)
    val spatialDefaultRect = spring<Rect>(dampingRatio = 0.9f, stiffness = 700f)
    val colorFast = spring<Color>(dampingRatio = 1f, stiffness = 3800f)
    val colorDefault = spring<Color>(dampingRatio = 1f, stiffness = 1600f)
    val countUp = tween<Float>(durationMillis = 900, easing = FastOutSlowInEasing)
}

val LocalReduceMotion = staticCompositionLocalOf { false }

@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    var scaleZero by remember { mutableStateOf(readAnimatorScaleZero(context)) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                scaleZero = readAnimatorScaleZero(context)
            }
        }
        context.contentResolver.registerContentObserver(
            Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE),
            false,
            observer,
        )
        onDispose { context.contentResolver.unregisterContentObserver(observer) }
    }
    return scaleZero
}

private fun readAnimatorScaleZero(context: Context): Boolean = runCatching {
    Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
}.getOrDefault(false)
