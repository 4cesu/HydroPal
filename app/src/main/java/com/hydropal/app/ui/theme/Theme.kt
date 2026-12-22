package com.hydropal.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.hydropal.app.R
import com.hydropal.app.data.ThemeChoice

/** Colour roles from design/DESIGN.md. */
@Immutable
data class HydroColors(
    val background: Color,
    val card: Color,
    val ink: Color,
    val softInk: Color,
    val teal: Color,
    val bar: Color,
    val line: Color,
    val danger: Color,
    val accent: Color = Color(0xFFFFAB7E),
    val onAccent: Color = Color(0xFF12454F),
)

val LightColors = HydroColors(
    background = Color(0xFFDDF4F1),
    card = Color.White,
    ink = Color(0xFF12454F),
    softInk = Color(0xFF4A6D75),
    teal = Color(0xFF0B7285),
    bar = Color(0xFF1F93A6),
    line = Color(0xFFCFE6E4),
    danger = Color(0xFFA3341C),
)

val DarkColors = HydroColors(
    background = Color(0xFF0C2A32),
    card = Color(0xFF143C47),
    ink = Color(0xFFE4F7F5),
    softInk = Color(0xFFA9C9CD),
    teal = Color(0xFF7FDBE4),
    bar = Color(0xFF4BB9C8),
    line = Color(0xFF2A5661),
    danger = Color(0xFFFFB4A0),
)

private val LocalHydroColors = staticCompositionLocalOf { LightColors }

val hydroColors: HydroColors
    @Composable get() = LocalHydroColors.current

@OptIn(ExperimentalTextApi::class)
private val Baloo = FontFamily(
    listOf(500, 600, 700, 800).map { weight ->
        Font(
            R.font.baloo2,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
        )
    },
)

private fun style(size: Int, weight: Int, line: Int) =
    TextStyle(fontFamily = Baloo, fontSize = size.sp, fontWeight = FontWeight(weight), lineHeight = line.sp)

private val HydroTypography = Typography(
    displayLarge = style(72, 800, 76),
    displayMedium = style(44, 800, 48),
    displaySmall = style(34, 800, 40),
    headlineLarge = style(28, 700, 34),
    headlineMedium = style(24, 700, 29),
    headlineSmall = style(23, 700, 28),
    titleLarge = style(21, 700, 26),
    titleMedium = style(17, 700, 22),
    titleSmall = style(16, 600, 21),
    bodyLarge = style(17, 500, 23),
    bodyMedium = style(15, 500, 20),
    bodySmall = style(14, 500, 19),
    labelLarge = style(16, 600, 21),
    labelMedium = style(13, 600, 17),
    labelSmall = style(13, 600, 17),
)

@Composable
fun isDark(choice: ThemeChoice): Boolean = when (choice) {
    ThemeChoice.SYSTEM -> isSystemInDarkTheme()
    ThemeChoice.LIGHT -> false
    ThemeChoice.DARK -> true
}

@Composable
fun HydroPalTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val scheme = base.copy(
        primary = colors.teal,
        onPrimary = colors.card,
        primaryContainer = colors.background,
        onPrimaryContainer = colors.ink,
        secondary = colors.teal,
        onSecondary = colors.card,
        secondaryContainer = colors.background,
        onSecondaryContainer = colors.ink,
        tertiaryContainer = colors.background,
        onTertiaryContainer = colors.ink,
        background = colors.background,
        onBackground = colors.ink,
        surface = colors.card,
        onSurface = colors.ink,
        surfaceVariant = colors.background,
        onSurfaceVariant = colors.softInk,
        surfaceContainerLowest = colors.card,
        surfaceContainerLow = colors.card,
        surfaceContainer = colors.card,
        surfaceContainerHigh = colors.card,
        surfaceContainerHighest = colors.background,
        outline = colors.softInk,
        outlineVariant = colors.line,
        error = colors.danger,
        onError = colors.card,
    )
    CompositionLocalProvider(LocalHydroColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = HydroTypography, content = content)
    }
}
