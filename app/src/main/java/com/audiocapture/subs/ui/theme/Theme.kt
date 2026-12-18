package com.audiocapture.subs.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.audiocapture.subs.R

/** Brand colors used where the wallpaper-based dynamic palette is unavailable. */
object Brand {
    val Indigo = Color(0xFF4F46E5)
    val Teal = Color(0xFF0D9488)
    val Pink = Color(0xFFDB2777)
    val Live = Color(0xFFEF4444)
}

private val LightColors = lightColorScheme(
    primary = Brand.Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF1E1B4B),
    secondary = Brand.Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFCCFBF1),
    onSecondaryContainer = Color(0xFF042F2E),
    tertiary = Brand.Pink,
    tertiaryContainer = Color(0xFFFCE7F3),
    onTertiaryContainer = Color(0xFF500724),
    background = Color(0xFFFBFAFF),
    surface = Color(0xFFFBFAFF),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF6F4FD),
    surfaceContainer = Color(0xFFF0EEFA),
    surfaceContainerHigh = Color(0xFFEAE7F6),
    surfaceContainerHighest = Color(0xFFE4E1F2),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = Color(0xFF115E59),
    onSecondaryContainer = Color(0xFFCCFBF1),
    tertiary = Color(0xFFF9A8D4),
    tertiaryContainer = Color(0xFF831843),
    onTertiaryContainer = Color(0xFFFCE7F3),
    background = Color(0xFF0F0E17),
    surface = Color(0xFF0F0E17),
    surfaceContainerLowest = Color(0xFF0A0910),
    surfaceContainerLow = Color(0xFF15131F),
    surfaceContainer = Color(0xFF1A1825),
    surfaceContainerHigh = Color(0xFF232032),
    surfaceContainerHighest = Color(0xFF2C2940),
)

@OptIn(ExperimentalTextApi::class)
private fun rubik(weight: Int) = Font(
    resId = R.font.rubik,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val Rubik = FontFamily(rubik(400), rubik(500), rubik(600), rubik(700), rubik(800))

private val AppTypography = Typography().run {
    Typography(
        displayLarge = displayLarge.copy(fontFamily = Rubik, fontWeight = FontWeight.Bold),
        displayMedium = displayMedium.copy(fontFamily = Rubik, fontWeight = FontWeight.Bold),
        displaySmall = displaySmall.copy(fontFamily = Rubik, fontWeight = FontWeight.Bold),
        headlineLarge = headlineLarge.copy(fontFamily = Rubik, fontWeight = FontWeight.Bold),
        headlineMedium = headlineMedium.copy(fontFamily = Rubik, fontWeight = FontWeight.Bold),
        headlineSmall = headlineSmall.copy(fontFamily = Rubik, fontWeight = FontWeight.SemiBold),
        titleLarge = titleLarge.copy(fontFamily = Rubik, fontWeight = FontWeight.SemiBold),
        titleMedium = titleMedium.copy(fontFamily = Rubik, fontWeight = FontWeight.SemiBold),
        titleSmall = titleSmall.copy(fontFamily = Rubik, fontWeight = FontWeight.Medium),
        bodyLarge = bodyLarge.copy(fontFamily = Rubik),
        bodyMedium = bodyMedium.copy(fontFamily = Rubik),
        bodySmall = bodySmall.copy(fontFamily = Rubik),
        labelLarge = labelLarge.copy(fontFamily = Rubik, fontWeight = FontWeight.SemiBold),
        labelMedium = labelMedium.copy(fontFamily = Rubik, fontWeight = FontWeight.Medium),
        labelSmall = labelSmall.copy(fontFamily = Rubik, fontWeight = FontWeight.Medium),
    )
}

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

@Composable
fun LiveSubsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colors, typography = AppTypography, shapes = AppShapes, content = content)
}
