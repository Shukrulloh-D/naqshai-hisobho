package com.note.fehrist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.note.fehrist.R

/** Brand colors, taken from the logo. The palette is the same as on the web (globals.css). */
object Brand {
    val Green = Color(0xFF1E6B45)
    val Gold = Color(0xFFF2C14E)
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF14593A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCEBE2),
    onPrimaryContainer = Color(0xFF0B3522),
    secondary = Color(0xFF4A5A51),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3EAE6),
    onSecondaryContainer = Color(0xFF14231B),
    tertiary = Color(0xFF7A5900),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFEFBF),
    onTertiaryContainer = Color(0xFF3A2A00),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF121A16),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121A16),
    surfaceVariant = Color(0xFFE5E9E7),
    onSurfaceVariant = Color(0xFF56615B),
    surfaceTint = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8F7),
    surfaceContainer = Color(0xFFEFF2F0),
    surfaceContainerHigh = Color(0xFFE5E9E7),
    surfaceContainerHighest = Color(0xFFDDE2DF),
    inverseSurface = Color(0xFF1B2420),
    inverseOnSurface = Color(0xFFF4F7F5),
    outline = Color(0xFF7B8780),
    outlineVariant = Color(0xFFD7DDDA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF84CBA0),
    onPrimary = Color(0xFF06281A),
    primaryContainer = Color(0xFF1F4A35),
    onPrimaryContainer = Color(0xFFC4EBD3),
    secondary = Color(0xFFB7C6BE),
    onSecondary = Color(0xFF1F2C25),
    secondaryContainer = Color(0xFF2B3832),
    onSecondaryContainer = Color(0xFFDBE7E0),
    tertiary = Color(0xFFF2C14E),
    onTertiary = Color(0xFF3A2A00),
    tertiaryContainer = Color(0xFF4A3C12),
    onTertiaryContainer = Color(0xFFFFE6A3),
    background = Color(0xFF131816),
    onBackground = Color(0xFFE6EBE8),
    surface = Color(0xFF131816),
    onSurface = Color(0xFFE6EBE8),
    surfaceVariant = Color(0xFF29312D),
    onSurfaceVariant = Color(0xFFA3AEA8),
    surfaceTint = Color(0xFF131816),
    surfaceContainerLowest = Color(0xFF0E1210),
    surfaceContainerLow = Color(0xFF191F1C),
    surfaceContainer = Color(0xFF1F2623),
    surfaceContainerHigh = Color(0xFF29312D),
    surfaceContainerHighest = Color(0xFF333C38),
    inverseSurface = Color(0xFFE6EBE8),
    inverseOnSurface = Color(0xFF1B2420),
    outline = Color(0xFF76827C),
    outlineVariant = Color(0xFF323B37),
)

/** Right and wrong answers in the quiz: calmer than the Material error red, separate for each theme. */
data class AnswerColors(val right: Color, val rightContainer: Color, val wrong: Color, val wrongContainer: Color)

private val LightAnswerColors = AnswerColors(
    right = Color(0xFF2A7A4B),
    rightContainer = Color(0xFFE2F2E8),
    wrong = Color(0xFFAD3F35),
    wrongContainer = Color(0xFFFAE8E5),
)

private val DarkAnswerColors = AnswerColors(
    right = Color(0xFF7CC896),
    rightContainer = Color(0xFF1A3324),
    wrong = Color(0xFFE79A90),
    wrongContainer = Color(0xFF3A2320),
)

val LocalAnswerColors = staticCompositionLocalOf { LightAnswerColors }

/** The favorite star and the marker under the opened account in the list. */
data class HighlightColors(val star: Color, val marker: Color)

private val LightHighlight = HighlightColors(star = Color(0xFFD99A00), marker = Color(0xFFFFF4CC))
private val DarkHighlight = HighlightColors(star = Brand.Gold, marker = Color(0xFF3A321A))

val LocalHighlightColors = staticCompositionLocalOf { LightHighlight }

/** Almost square corners, as in a printed ledger. Buttons take `shapes.small` (see Soft.kt). */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Golos Text (Paratype, OFL): has the Tajik letters ҳ ҷ қ ғ ӣ ӯ, which system fonts of some phones draw differently. */
private val Golos = FontFamily(
    Font(R.font.golos_regular, FontWeight.Normal),
    Font(R.font.golos_medium, FontWeight.Medium),
    Font(R.font.golos_semibold, FontWeight.SemiBold),
    Font(R.font.golos_bold, FontWeight.Bold),
)

/** Digits of equal width ("tnum") keep account numbers in straight columns without a monospace font. */
private fun TextStyle.golos() = copy(fontFamily = Golos, fontFeatureSettings = "tnum", letterSpacing = 0.sp)

private val AppTypography = Typography().run {
    copy(
        displayLarge = displayLarge.golos(),
        displayMedium = displayMedium.golos(),
        displaySmall = displaySmall.golos(),
        headlineLarge = headlineLarge.golos(),
        headlineMedium = headlineMedium.golos(),
        headlineSmall = headlineSmall.golos(),
        titleLarge = titleLarge.golos(),
        titleMedium = titleMedium.golos(),
        titleSmall = titleSmall.golos(),
        bodyLarge = bodyLarge.golos(),
        bodyMedium = bodyMedium.golos(),
        bodySmall = bodySmall.golos(),
        labelLarge = labelLarge.golos(),
        labelMedium = labelMedium.golos(),
        labelSmall = labelSmall.golos(),
    )
}

@Composable
fun FehristTheme(darkTheme: Boolean, textScale: Float = 1f, content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalDensity provides Density(density.density, density.fontScale * textScale),
        LocalAnswerColors provides if (darkTheme) DarkAnswerColors else LightAnswerColors,
        LocalHighlightColors provides if (darkTheme) DarkHighlight else LightHighlight,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = AppShapes,
            typography = AppTypography,
            content = content,
        )
    }
}
