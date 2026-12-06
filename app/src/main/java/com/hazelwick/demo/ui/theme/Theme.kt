@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.hazelwick.demo.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.hazelwick.demo.R

/** BRAND.md colour tokens, light only. */
object Brand {
    val Cream = Color(0xFFFFF8EE)
    val Surface = Color(0xFFFFFFFF)
    val SurfaceAlt = Color(0xFFF6EBDD)
    val Ink = Color(0xFF2B1D14)
    val InkMuted = Color(0xFF6E5A4B)
    val Line = Color(0xFFE7D8C6)
    val Primary = Color(0xFF8A3B12)
    val PrimaryPressed = Color(0xFF6B2D0D)
    val Accent = Color(0xFFE0A030)
    val AccentSoft = Color(0xFFFBE9C2)
    val Sage = Color(0xFF5F7F5B)
    val SageSoft = Color(0xFFE3EEDF)
    val Danger = Color(0xFFB3261E)
    val DangerSoft = Color(0xFFFBE4E2)
}

private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Fraunces = FontFamily(variable(R.font.fraunces_var, 600), variable(R.font.fraunces_var, 700))
val NunitoSans = FontFamily(
    variable(R.font.nunito_sans_var, 400),
    variable(R.font.nunito_sans_var, 600),
    variable(R.font.nunito_sans_var, 700),
)
val JetBrainsMono = FontFamily(variable(R.font.jetbrains_mono_var, 600))

/** Scale from BRAND.md (size / line height). */
val CodeStyle = TextStyle(
    fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold,
    fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = 0.12.em,
)
val SmallCodeStyle = CodeStyle.copy(fontSize = 16.sp, lineHeight = 24.sp)

private val HazelwickTypography = Typography(
    displayLarge = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    displayMedium = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.Bold, fontSize = 32.sp, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    headlineSmall = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 24.sp, lineHeight = 30.sp),
    titleMedium = TextStyle(fontFamily = Fraunces, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodySmall = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp),
    labelMedium = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelSmall = TextStyle(fontFamily = NunitoSans, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
)

private val HazelwickShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

private val HazelwickColors = lightColorScheme(
    primary = Brand.Primary,
    onPrimary = Color.White,
    primaryContainer = Brand.AccentSoft,
    onPrimaryContainer = Brand.Ink,
    secondary = Brand.Sage,
    onSecondary = Color.White,
    secondaryContainer = Brand.SageSoft,
    onSecondaryContainer = Brand.Ink,
    tertiary = Brand.Accent,
    onTertiary = Brand.Ink,
    background = Brand.Cream,
    onBackground = Brand.Ink,
    surface = Brand.Surface,
    onSurface = Brand.Ink,
    surfaceVariant = Brand.SurfaceAlt,
    onSurfaceVariant = Brand.InkMuted,
    surfaceContainerLowest = Brand.Surface,
    surfaceContainerLow = Brand.Surface,
    surfaceContainer = Brand.Surface,
    surfaceContainerHigh = Brand.Surface,
    surfaceContainerHighest = Brand.SurfaceAlt,
    outline = Brand.Line,
    outlineVariant = Brand.Line,
    error = Brand.Danger,
    onError = Color.White,
    errorContainer = Brand.DangerSoft,
    onErrorContainer = Brand.Danger,
)

@Composable
fun HazelwickTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = HazelwickColors, typography = HazelwickTypography, shapes = HazelwickShapes, content = content)
}
