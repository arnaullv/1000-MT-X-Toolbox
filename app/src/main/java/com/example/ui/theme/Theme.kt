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

@Immutable
data class MtxExtendedColors(
    val hairline: Color,
    val surfaceSecondary: Color,
    val positive: Color,
    val positiveContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val isDark: Boolean,
)

val LocalMtxColors = staticCompositionLocalOf {
    MtxExtendedColors(
        hairline = LightHairline,
        surfaceSecondary = LightSurfaceSecondary,
        positive = StatusGreenLight,
        positiveContainer = StatusGreenBgLight,
        warning = StatusAmberLight,
        warningContainer = StatusAmberBgLight,
        danger = StatusRedLight,
        dangerContainer = StatusRedBgLight,
        isDark = false,
    )
}

private val LightColors = lightColorScheme(
    primary = SystemBlueLight,
    onPrimary = Color.White,
    primaryContainer = SystemBlueContainerLight,
    onPrimaryContainer = SystemBlueLight,
    secondary = Color(0xFF5856D6),
    onSecondary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSecondary,
    onSurfaceVariant = LightTextSecondary,
    outline = LightHairline,
    outlineVariant = LightHairline,
    error = StatusRedLight,
    onError = Color.White,
    errorContainer = StatusRedBgLight,
    onErrorContainer = StatusRedLight,
)

private val DarkColors = darkColorScheme(
    primary = SystemBlueDark,
    onPrimary = Color.White,
    primaryContainer = SystemBlueContainerDark,
    onPrimaryContainer = Color(0xFF70B7FF),
    secondary = Color(0xFF5E5CE6),
    onSecondary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceSecondary,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkHairline,
    outlineVariant = DarkHairline,
    error = StatusRedDark,
    onError = Color.White,
    errorContainer = StatusRedBgDark,
    onErrorContainer = StatusRedDark,
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun MtxDiagTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val extended = if (darkTheme) {
        MtxExtendedColors(
            hairline = DarkHairline,
            surfaceSecondary = DarkSurfaceSecondary,
            positive = StatusGreenDark,
            positiveContainer = StatusGreenBgDark,
            warning = StatusAmberDark,
            warningContainer = StatusAmberBgDark,
            danger = StatusRedDark,
            dangerContainer = StatusRedBgDark,
            isDark = true,
        )
    } else {
        MtxExtendedColors(
            hairline = LightHairline,
            surfaceSecondary = LightSurfaceSecondary,
            positive = StatusGreenLight,
            positiveContainer = StatusGreenBgLight,
            warning = StatusAmberLight,
            warningContainer = StatusAmberBgLight,
            danger = StatusRedLight,
            dangerContainer = StatusRedBgLight,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalMtxColors provides extended) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            shapes = AppShapes,
            content = content,
        )
    }
}
