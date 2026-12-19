package ir.kuchik.design

import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun vazir(weight: Int) = Font(
    resId = R.font.vazirmatn,
    weight = FontWeight(weight),
    style = FontStyle.Normal,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Vazirmatn = FontFamily(
    vazir(100), vazir(300), vazir(400), vazir(500),
    vazir(600), vazir(700), vazir(800), vazir(900),
)

/**
 * `includeFontPadding = false` plus a centred line-height box is what makes text
 * sit on the same optical line as the icons, chips and numbers next to it. With
 * the default padding, Persian glyphs carry ~2dp of extra leading above the cap
 * height, which is why buttons and badges looked "one pixel off" everywhere.
 */
private fun style(size: Int, height: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Vazirmatn,
    fontSize = size.sp,
    lineHeight = height.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.sp,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        alignment = LineHeightStyle.Alignment.Center,
        trim = LineHeightStyle.Trim.None,
    ),
)

/**
 * Tracking is not a taste question here: Persian is a connected script, and the
 * negative letter-spacing that makes a Latin headline look tight visibly breaks
 * the joins between letters. So the ladder exists twice - once for Persian with
 * zero tracking, once for Latin with the tighter rhythm (U3).
 */
private val PersianTypography = Typography(
    displayLarge = style(57, 64, 800, 0.0),
    displayMedium = style(45, 52, 800, 0.0),
    displaySmall = style(36, 44, 700, 0.0),
    headlineLarge = style(32, 40, 700, 0.0),
    headlineMedium = style(28, 36, 700, 0.0),
    headlineSmall = style(24, 32, 700, 0.0),
    titleLarge = style(22, 30, 600, 0.0),
    titleMedium = style(18, 26, 600, 0.0),
    titleSmall = style(15, 21, 600, 0.0),
    bodyLarge = style(17, 28, 400, 0.0),
    bodyMedium = style(15, 24, 400, 0.0),
    bodySmall = style(13, 21, 400, 0.0),
    labelLarge = style(15, 20, 700, 0.0),
    labelMedium = style(13, 18, 600, 0.0),
    labelSmall = style(11, 16, 700, 0.0),
)

private val LatinTypography = Typography(
    displayLarge = style(57, 64, 800, -0.6),
    displayMedium = style(45, 52, 800, -0.6),
    displaySmall = style(36, 44, 700, -0.4),
    headlineLarge = style(32, 40, 700, -0.3),
    headlineMedium = style(28, 36, 700, -0.2),
    headlineSmall = style(24, 32, 700),
    titleLarge = style(22, 30, 600),
    titleMedium = style(18, 26, 600),
    titleSmall = style(15, 21, 600),
    bodyLarge = style(17, 28, 400),
    bodyMedium = style(15, 24, 400),
    bodySmall = style(13, 21, 400),
    labelLarge = style(15, 20, 700),
    labelMedium = style(13, 18, 600),
    labelSmall = style(11, 16, 700, 0.1),
)

val KuchikTypography: Typography = PersianTypography

/** The ladder that matches the language actually on screen. */
@Composable
fun kuchikTypography(): Typography {
    val persian = LocalConfiguration.current.locales[0]?.language == "fa"
    return remember(persian) { if (persian) PersianTypography else LatinTypography }
}
