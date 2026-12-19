package ir.kuchik.design

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import ir.kuchik.core.model.ThemeMode

/** Royal violet — the signature colour of the app. */
private val Royal = Color(0xFF5A34D6)

/** Champagne gold — reserved for savings, pro features and hero numbers. */
private val Gold = Color(0xFFC9A227)
private val GoldInkLight = Color(0xFF7F5C12)
private val GoldInkDark = Color(0xFFE8C87E)

val KuchikLightScheme: ColorScheme = lightColorScheme(
    primary = Royal,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9E1FF),
    onPrimaryContainer = Color(0xFF1D0A55),
    // A muted violet-grey, not a second brand hue: violet = action, gold = reward,
    // everything else is neutral. Three competing accents is what reads as "unbalanced".
    secondary = Color(0xFF5A5370),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E0EE),
    onSecondaryContainer = Color(0xFF1B1726),
    tertiary = GoldInkLight,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFF7E7BE),
    onTertiaryContainer = Color(0xFF2A1F00),
    surface = Color(0xFFFBF8F3),
    onSurface = Color(0xFF1A1614),
    surfaceVariant = Color(0xFFEDE6DE),
    onSurfaceVariant = Color(0xFF56504C),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F2EC),
    surfaceContainer = Color(0xFFF3EDE6),
    surfaceContainerHigh = Color(0xFFEDE6DE),
    surfaceContainerHighest = Color(0xFFE6DED5),
    outline = Color(0xFF8A817A),
    outlineVariant = Color(0xFFD9D0C7),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    inverseSurface = Color(0xFF2A2521),
    inverseOnSurface = Color(0xFFF7F2EC),
)

val KuchikDarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFCEBCFF),
    onPrimary = Color(0xFF2A1173),
    primaryContainer = Color(0xFF4A2F9E),
    onPrimaryContainer = Color(0xFFE9E1FF),
    secondary = Color(0xFFC7C0DA),
    onSecondary = Color(0xFF2C2740),
    secondaryContainer = Color(0xFF34304A),
    onSecondaryContainer = Color(0xFFE4E0EE),
    tertiary = GoldInkDark,
    onTertiary = Color(0xFF3B2C00),
    tertiaryContainer = Color(0xFF574100),
    onTertiaryContainer = Color(0xFFF7E7BE),
    surface = Color(0xFF100E14),
    onSurface = Color(0xFFF1ECF6),
    surfaceVariant = Color(0xFF2A2531),
    onSurfaceVariant = Color(0xFFC8C1CF),
    surfaceContainerLowest = Color(0xFF0A080D),
    surfaceContainerLow = Color(0xFF151219),
    surfaceContainer = Color(0xFF1A171F),
    surfaceContainerHigh = Color(0xFF221E28),
    surfaceContainerHighest = Color(0xFF2A2531),
    outline = Color(0xFF9A93A2),
    outlineVariant = Color(0xFF3A3542),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    inverseSurface = Color(0xFFF1ECF6),
    inverseOnSurface = Color(0xFF1A171F),
)

val KuchikAmoledScheme: ColorScheme = KuchikDarkScheme.copy(
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF08070A),
    surfaceContainer = Color(0xFF0E0D11),
    surfaceContainerHigh = Color(0xFF16141A),
    surfaceContainerHighest = Color(0xFF1D1A22),
    surfaceVariant = Color(0xFF1D1A22),
)

/**
 * Brand extras that Material's colour roles cannot express: the champagne accent,
 * hairline borders and the gradient stops used by cards and the primary action.
 */
@Immutable
data class KuchikAccents(
    val gold: Color,
    val goldText: Color,
    val hairline: Color,
    val cardTop: Color,
    val cardBottom: Color,
    val glow: Color,
    val isDark: Boolean,
) {
    val goldGradient: Brush = Brush.linearGradient(listOf(goldText, gold))

    val cardGradient: Brush = Brush.verticalGradient(listOf(cardTop, cardBottom))
}

private val LightAccents = KuchikAccents(
    gold = Gold,
    goldText = GoldInkLight,
    hairline = Color(0x1A1A1614),
    cardTop = Color(0xFFFFFFFF),
    cardBottom = Color(0xFFF6F1EA),
    glow = Color(0xFF5A34D6),
    isDark = false,
)

private val DarkAccents = KuchikAccents(
    gold = GoldInkDark,
    goldText = GoldInkDark,
    hairline = Color(0x1FFFFFFF),
    cardTop = Color(0xFF1C1922),
    cardBottom = Color(0xFF151219),
    glow = Color(0xFF8B6BFF),
    isDark = true,
)

private val AmoledAccents = DarkAccents.copy(
    cardTop = Color(0xFF131117),
    cardBottom = Color(0xFF07060A),
)

val LocalKuchikAccents = staticCompositionLocalOf { LightAccents }

@Composable
fun rememberKuchikScheme(mode: ThemeMode, dynamicColor: Boolean = false): ColorScheme {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }
    if (mode == ThemeMode.AMOLED) return KuchikAmoledScheme
    val context = LocalContext.current
    return remember(mode, dark, dynamicColor) {
        if (dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            if (dark) KuchikDarkScheme else KuchikLightScheme
        }
    }
}

@Composable
fun KuchikTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val scheme = rememberKuchikScheme(mode, dynamicColor)
    val typography = kuchikTypography()
    val reduceMotion = rememberReduceMotion()
    val haptics = rememberKuchikHaptics()
    val dark = scheme.surface.luminance() < 0.4f
    val accents = remember(scheme, dark) {
        when {
            scheme.surface == Color.Black -> AmoledAccents
            dark -> DarkAccents
            else -> LightAccents
        }
    }
    CompositionLocalProvider(
        LocalReduceMotion provides reduceMotion,
        LocalHaptics provides haptics,
        LocalKuchikAccents provides accents,
    ) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.expressive(),
            typography = typography,
            shapes = KuchikShapes,
            content = content,
        )
    }
}

