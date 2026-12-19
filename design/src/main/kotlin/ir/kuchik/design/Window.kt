package ir.kuchik.design

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class KuchikWindow { COMPACT, MEDIUM, EXPANDED }

val LocalKuchikWindow = staticCompositionLocalOf { KuchikWindow.COMPACT }

@Composable
fun ProvideWindowSize(content: @Composable () -> Unit) {
    BoxWithConstraints {
        val window = when {
            maxWidth < 600.dp -> KuchikWindow.COMPACT
            maxWidth < 840.dp -> KuchikWindow.MEDIUM
            else -> KuchikWindow.EXPANDED
        }
        CompositionLocalProvider(LocalKuchikWindow provides window, content = content)
    }
}

@Composable
fun screenPadding(): Dp = when (LocalKuchikWindow.current) {
    KuchikWindow.COMPACT -> 20.dp
    KuchikWindow.MEDIUM -> 32.dp
    KuchikWindow.EXPANDED -> 48.dp
}

@Composable
fun isWideWindow(): Boolean = LocalKuchikWindow.current != KuchikWindow.COMPACT
