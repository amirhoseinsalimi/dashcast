package dev.carmirror.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.carmirror.app.data.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF1F4FD8),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE4FF),
    onPrimaryContainer = Color(0xFF00174D),
    secondary = Color(0xFF53565E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7E7EB),
    onSecondaryContainer = Color(0xFF17181B),
    tertiary = Color(0xFF7D5700),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDEA6),
    onTertiaryContainer = Color(0xFF271900),
    background = Color(0xFFFBFBFC),
    onBackground = Color(0xFF17181B),
    surface = Color(0xFFFBFBFC),
    onSurface = Color(0xFF17181B),
    surfaceVariant = Color(0xFFEEEEF1),
    onSurfaceVariant = Color(0xFF53565E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F4F6),
    surfaceContainer = Color(0xFFEEEEF1),
    surfaceContainerHigh = Color(0xFFE7E7EB),
    surfaceContainerHighest = Color(0xFFDFDFE5),
    inverseSurface = Color(0xFF17181B),
    inverseOnSurface = Color(0xFFFBFBFC),
    outline = Color(0xFF777A83),
    outlineVariant = Color(0xFFC9CAD1),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFB5C4FF),
    onPrimary = Color(0xFF002A78),
    primaryContainer = Color(0xFF17388F),
    onPrimaryContainer = Color(0xFFDCE4FF),
    secondary = Color(0xFFB9BBC4),
    onSecondary = Color(0xFF17181B),
    secondaryContainer = Color(0xFF282A2E),
    onSecondaryContainer = Color(0xFFE4E4E8),
    tertiary = Color(0xFFF2BE5C),
    onTertiary = Color(0xFF271900),
    tertiaryContainer = Color(0xFF5C4100),
    onTertiaryContainer = Color(0xFFFFDEA6),
    background = Color(0xFF111214),
    onBackground = Color(0xFFE4E4E8),
    surface = Color(0xFF111214),
    onSurface = Color(0xFFE4E4E8),
    surfaceVariant = Color(0xFF1E1F22),
    onSurfaceVariant = Color(0xFFB9BBC4),
    surfaceContainerLowest = Color(0xFF0B0C0E),
    surfaceContainerLow = Color(0xFF18191C),
    surfaceContainer = Color(0xFF1E1F22),
    surfaceContainerHigh = Color(0xFF282A2E),
    surfaceContainerHighest = Color(0xFF32343A),
    inverseSurface = Color(0xFFE4E4E8),
    inverseOnSurface = Color(0xFF17181B),
    outline = Color(0xFF8F929B),
    outlineVariant = Color(0xFF3B3E46),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6)
)

@Immutable
data class CarMirrorExtendedColors(
    val isDark: Boolean,
    val stageLiveBg: Color,
    val stageLiveFg: Color,
    val stageLiveDot: Color,
    val stageNeedsBg: Color,
    val stageNeedsFg: Color,
    val stageNeedsDot: Color,
    val stageIdleBg: Color,
    val stageIdleFg: Color,
    val sheetBg: Color,
    val sheetCardBg: Color,
    val setupActiveCardBg: Color,
    val setupActiveCardFg: Color,
    val setupActiveButtonBg: Color,
    val setupActiveButtonFg: Color,
    val badgeStepBg: Color,
    val badgeStepFg: Color,
    val previewBezel: Color,
    val previewScreen: Color,
    val previewRailInactive: Color,
    val previewRailLive: Color,
    val previewRailAmber: Color
)

private val LightExtendedColors = CarMirrorExtendedColors(
    isDark = false,
    stageLiveBg = Color(0xFF1F4FD8),
    stageLiveFg = Color(0xFFFFFFFF),
    stageLiveDot = Color(0xFFFFFFFF),
    stageNeedsBg = Color(0xFFFFDEA6),
    stageNeedsFg = Color(0xFF271900),
    stageNeedsDot = Color(0xFF7D5700),
    stageIdleBg = Color(0xFFE7E7EB),
    stageIdleFg = Color(0xFF17181B),
    sheetBg = Color(0xFFF4F4F6),
    sheetCardBg = Color(0xFFFFFFFF),
    setupActiveCardBg = Color(0xFF1F4FD8),
    setupActiveCardFg = Color(0xFFFFFFFF),
    setupActiveButtonBg = Color(0xFFFFFFFF),
    setupActiveButtonFg = Color(0xFF00174D),
    badgeStepBg = Color(0xFFFFDEA6),
    badgeStepFg = Color(0xFF271900),
    previewBezel = Color(0xFF0B0C0E),
    previewScreen = Color(0xFF1B1D21),
    previewRailInactive = Color(0xFF4A4D55),
    previewRailLive = Color(0xFF8FA8FF),
    previewRailAmber = Color(0xFFFFC65C)
)

private val DarkExtendedColors = CarMirrorExtendedColors(
    isDark = true,
    stageLiveBg = Color(0xFF17388F),
    stageLiveFg = Color(0xFFFFFFFF),
    stageLiveDot = Color(0xFFFFFFFF),
    stageNeedsBg = Color(0xFF5C4100),
    stageNeedsFg = Color(0xFFFFDEA6),
    stageNeedsDot = Color(0xFFF2BE5C),
    stageIdleBg = Color(0xFF282A2E),
    stageIdleFg = Color(0xFFE4E4E8),
    sheetBg = Color(0xFF18191C),
    sheetCardBg = Color(0xFF24262B),
    setupActiveCardBg = Color(0xFF17388F),
    setupActiveCardFg = Color(0xFFFFFFFF),
    setupActiveButtonBg = Color(0xFFDCE4FF),
    setupActiveButtonFg = Color(0xFF00174D),
    badgeStepBg = Color(0xFF5C4100),
    badgeStepFg = Color(0xFFFFDEA6),
    previewBezel = Color(0xFF0B0C0E),
    previewScreen = Color(0xFF1B1D21),
    previewRailInactive = Color(0xFF4A4D55),
    previewRailLive = Color(0xFF8FA8FF),
    previewRailAmber = Color(0xFFFFC65C)
)

val LocalCarMirrorColors = staticCompositionLocalOf { LightExtendedColors }

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp)
)

private fun buildTypography(isRtl: Boolean): Typography = Typography(
    headlineLarge = TextStyle(
        fontSize = if (isRtl) 30.sp else 32.sp,
        lineHeight = if (isRtl) 44.sp else 40.sp,
        fontWeight = if (isRtl) FontWeight.Bold else FontWeight(680),
        letterSpacing = if (isRtl) 0.sp else (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontSize = if (isRtl) 26.sp else 28.sp,
        lineHeight = if (isRtl) 36.sp else 34.sp,
        fontWeight = if (isRtl) FontWeight.Bold else FontWeight(680),
        letterSpacing = if (isRtl) 0.sp else (-0.2).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight(650)
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight(650)
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 23.sp,
        fontWeight = FontWeight.Normal
    ),
    bodyMedium = TextStyle(
        fontSize = 15.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 16.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight(600)
    ),
    labelMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight(600)
    ),
    labelSmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight(600)
    )
)

@Composable
fun CarMirrorTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalCarMirrorColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildTypography(isRtl),
            shapes = AppShapes,
            content = content
        )
    }
}
