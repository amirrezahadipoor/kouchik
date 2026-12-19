package ir.kuchik.design

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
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

private fun style(size: Int, height: Int, weight: Int, tracking: Double = 0.0) = TextStyle(
    fontFamily = Vazirmatn,
    fontSize = size.sp,
    lineHeight = height.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.sp,
)

val KuchikTypography = Typography(
    displayLarge = style(57, 64, 700, -0.5),
    displayMedium = style(45, 52, 700, -0.5),
    displaySmall = style(36, 44, 600),
    headlineLarge = style(32, 40, 700),
    headlineMedium = style(28, 36, 600),
    headlineSmall = style(24, 32, 600),
    titleLarge = style(22, 28, 600),
    titleMedium = style(18, 24, 600),
    titleSmall = style(15, 20, 600),
    bodyLarge = style(17, 26, 400),
    bodyMedium = style(15, 23, 400),
    bodySmall = style(13, 20, 400),
    labelLarge = style(15, 20, 600),
    labelMedium = style(13, 18, 600),
    labelSmall = style(11, 16, 600),
)
