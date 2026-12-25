package com.teamfund.manager.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.teamfund.manager.R

/** Lime always means money that arrived. Actions use the ink colour ([ColorScheme.primary]). */
val Lime = Color(0xFFD5F58A)
val OnLime = Color(0xFF23310F)

/** Colours on the dark scoreboard, the same in both themes. */
val OnBoard = Color(0xFFFFFFFF)
val OnBoardMuted = Color(0xFFC4CAB9)
val PegEmpty = Color(0xFF4A5043)

private val LightBackground = Color(0xFFF3F4F1)

val ColorScheme.board: Color get() = if (background == LightBackground) Color(0xFF20231E) else Color(0xFF0D100B)

/** Rule under a section heading. */
val ColorScheme.strongRule: Color get() = if (background == LightBackground) onSurface else outline

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF20231E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Lime,
    onPrimaryContainer = OnLime,
    secondary = Color(0xFF4F6132),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E7DC),
    onSecondaryContainer = Color(0xFF20231E),
    tertiary = Color(0xFF4F6132),
    onTertiary = Color(0xFFFFFFFF),
    background = LightBackground,
    onBackground = Color(0xFF20231E),
    surface = LightBackground,
    onSurface = Color(0xFF20231E),
    surfaceVariant = Color(0xFFE2E7DC),
    onSurfaceVariant = Color(0xFF5D6258),
    surfaceTint = Color(0xFF20231E),
    surfaceDim = Color(0xFFE2E7DC),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = LightBackground,
    surfaceContainerHigh = LightBackground,
    surfaceContainerHighest = Color(0xFFE2E7DC),
    outline = Color(0xFF72786A),
    outlineVariant = Color(0xFFCFD5C8),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFE4E7DE),
    onPrimary = Color(0xFF181C16),
    primaryContainer = Lime,
    onPrimaryContainer = OnLime,
    secondary = Color(0xFFBFCDA0),
    onSecondary = Color(0xFF29351B),
    secondaryContainer = Color(0xFF31362C),
    onSecondaryContainer = Color(0xFFE4E7DE),
    tertiary = Color(0xFFBFCDA0),
    onTertiary = Color(0xFF29351B),
    background = Color(0xFF181C16),
    onBackground = Color(0xFFE4E7DE),
    surface = Color(0xFF181C16),
    onSurface = Color(0xFFE4E7DE),
    surfaceVariant = Color(0xFF31362C),
    onSurfaceVariant = Color(0xFFC4CAB9),
    surfaceTint = Color(0xFFE4E7DE),
    surfaceDim = Color(0xFF181C16),
    surfaceBright = Color(0xFF31362C),
    surfaceContainerLowest = Color(0xFF0D100B),
    surfaceContainerLow = Color(0xFF22271F),
    surfaceContainer = Color(0xFF22271F),
    surfaceContainerHigh = Color(0xFF22271F),
    surfaceContainerHighest = Color(0xFF31362C),
    outline = Color(0xFF8F9686),
    outlineVariant = Color(0xFF434A3C),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold)
)
private val BarlowCondensed = FontFamily(Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold))

private fun barlow(size: Int, lineHeight: Int, weight: FontWeight) =
    TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size.sp, lineHeight = lineHeight.sp)

/** Scores and money: condensed figures of equal width, so columns line up. */
fun numberStyle(size: TextUnit) = TextStyle(
    fontFamily = BarlowCondensed,
    fontWeight = FontWeight.SemiBold,
    fontSize = size,
    lineHeight = size * 1.1f,
    fontFeatureSettings = "tnum"
)

private val AppTypography = Typography(
    displayLarge = barlow(44, 50, FontWeight.SemiBold),
    displayMedium = barlow(40, 46, FontWeight.SemiBold),
    displaySmall = barlow(36, 41, FontWeight.SemiBold),
    headlineLarge = barlow(32, 38, FontWeight.SemiBold),
    headlineMedium = barlow(28, 36, FontWeight.SemiBold),
    headlineSmall = barlow(26, 32, FontWeight.SemiBold),
    titleLarge = barlow(24, 31, FontWeight.SemiBold),
    titleMedium = barlow(20, 26, FontWeight.SemiBold),
    titleSmall = barlow(16, 22, FontWeight.SemiBold),
    bodyLarge = barlow(17, 23, FontWeight.Medium),
    bodyMedium = barlow(16, 22, FontWeight.Normal),
    bodySmall = barlow(14, 19, FontWeight.Normal),
    labelLarge = barlow(17, 22, FontWeight.SemiBold),
    labelMedium = barlow(15, 20, FontWeight.SemiBold),
    labelSmall = barlow(14, 19, FontWeight.Medium)
)

@Composable
fun TeamFundTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(4.dp),
            small = RoundedCornerShape(8.dp),
            medium = RoundedCornerShape(8.dp),
            large = RoundedCornerShape(12.dp),
            extraLarge = RoundedCornerShape(12.dp)
        ),
        content = content
    )
}
