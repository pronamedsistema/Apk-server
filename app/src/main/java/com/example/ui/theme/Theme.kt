package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

@Immutable
data class ServerExtendedColors(
    val isDark: Boolean,
    val statusOnline: Color,
    val statusOnlineBg: Color,
    val statusWarning: Color,
    val statusWarningBg: Color,
    val statusError: Color,
    val statusErrorBg: Color,
    val statusInfo: Color,
    val statusInfoBg: Color,
    val codeBackground: Color,
    val cardBorder: Color,
    val glowAccent: Color
)

private val DarkExtendedColors = ServerExtendedColors(
    isDark = true,
    statusOnline = EmeraldDark,
    statusOnlineBg = EmeraldDarkContainer,
    statusWarning = AmberDark,
    statusWarningBg = AmberDarkContainer,
    statusError = CoralDark,
    statusErrorBg = CoralDarkContainer,
    statusInfo = CyanDark,
    statusInfoBg = CyanDarkContainer,
    codeBackground = Color(0xFF070C16),
    cardBorder = DarkOutline,
    glowAccent = EmeraldDark.copy(alpha = 0.22f)
)

private val LightExtendedColors = ServerExtendedColors(
    isDark = false,
    statusOnline = EmeraldLight,
    statusOnlineBg = EmeraldLightContainer,
    statusWarning = AmberLight,
    statusWarningBg = AmberLightContainer,
    statusError = CoralLight,
    statusErrorBg = CoralLightContainer,
    statusInfo = CyanLight,
    statusInfoBg = CyanLightContainer,
    codeBackground = Color(0xFFF1F5F9),
    cardBorder = LightOutlineVariant,
    glowAccent = EmeraldLight.copy(alpha = 0.16f)
)

val LocalServerColors = staticCompositionLocalOf { DarkExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldDark,
    onPrimary = EmeraldDarkOn,
    primaryContainer = EmeraldDarkContainer,
    onPrimaryContainer = EmeraldDarkOnContainer,
    secondary = CyanDark,
    onSecondary = CyanDarkOn,
    secondaryContainer = CyanDarkContainer,
    onSecondaryContainer = CyanDarkOnContainer,
    tertiary = AmberDark,
    onTertiary = Color(0xFF2B1C00),
    tertiaryContainer = AmberDarkContainer,
    onTertiaryContainer = AmberDarkOnContainer,
    error = CoralDark,
    onError = Color(0xFF3E0A0D),
    errorContainer = CoralDarkContainer,
    onErrorContainer = CoralDarkOnContainer,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerLowest = Color(0xFF060A12),
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurfaceContainer,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    surfaceContainerHighest = DarkSurfaceContainerHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldLight,
    onPrimary = EmeraldLightOn,
    primaryContainer = EmeraldLightContainer,
    onPrimaryContainer = EmeraldLightOnContainer,
    secondary = CyanLight,
    onSecondary = CyanLightOn,
    secondaryContainer = CyanLightContainer,
    onSecondaryContainer = CyanLightOnContainer,
    tertiary = AmberLight,
    onTertiary = Color.White,
    tertiaryContainer = AmberLightContainer,
    onTertiaryContainer = AmberLightOnContainer,
    error = CoralLight,
    onError = Color.White,
    errorContainer = CoralLightContainer,
    onErrorContainer = CoralLightOnContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ServidorWebTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalServerColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
