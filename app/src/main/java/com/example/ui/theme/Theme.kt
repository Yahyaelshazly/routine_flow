package com.example.ui.theme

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
data class RoutineFlowExtraColors(
    val border: Color,
    val accentSoft: Color,
    val accentText: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val streakText: Color,
    val streakContainer: Color,
    val streakBorder: Color,
    val danger: Color,
    val dangerContainer: Color,
    val violet: Color,
    val heatLevel1: Color,
    val heatLevel2: Color,
    val heatLevel3: Color
)

private val DarkExtraColors = RoutineFlowExtraColors(
    border = DarkBorder,
    accentSoft = AccentSoftDark,
    accentText = IndigoLightText,
    success = EmeraldSuccess,
    successContainer = EmeraldContainerDark,
    warning = AmberWarning,
    streakText = AmberTextDark,
    streakContainer = AmberContainer,
    streakBorder = AmberBorder,
    danger = DangerRedLight,
    dangerContainer = DangerContainer,
    violet = VioletAccent,
    heatLevel1 = HeatmapLevel1,
    heatLevel2 = HeatmapLevel2,
    heatLevel3 = HeatmapLevel3
)

private val LightExtraColors = RoutineFlowExtraColors(
    border = LightBorder,
    accentSoft = AccentSoftLight,
    accentText = IndigoPrimaryDark,
    success = EmeraldSuccess,
    successContainer = EmeraldContainerLight,
    warning = AmberWarning,
    streakText = AmberTextLight,
    streakContainer = AmberContainer,
    streakBorder = AmberBorder,
    danger = DangerRed,
    dangerContainer = DangerContainer,
    violet = VioletAccent,
    heatLevel1 = HeatmapLevel1,
    heatLevel2 = HeatmapLevel2,
    heatLevel3 = HeatmapLevel3
)

val LocalRoutineFlowColors = staticCompositionLocalOf { DarkExtraColors }

private val DarkColorScheme = darkColorScheme(
    primary = IndigoPrimary,
    onPrimary = Color.White,
    primaryContainer = AccentSoftDark,
    onPrimaryContainer = IndigoLightText,
    secondary = VioletAccent,
    onSecondary = Color.White,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkTextMuted,
    outline = DarkBorder,
    error = DangerRedLight,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRedLight
)

private val LightColorScheme = lightColorScheme(
    primary = IndigoPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = AccentSoftLight,
    onPrimaryContainer = IndigoPrimaryDark,
    secondary = VioletAccent,
    onSecondary = Color.White,
    tertiary = EmeraldSuccess,
    onTertiary = Color.White,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightTextMuted,
    outline = LightBorder,
    error = DangerRed,
    onError = Color.White,
    errorContainer = DangerContainer,
    onErrorContainer = DangerRed
)

val RoutineFlowShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun RoutineFlowTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors

    CompositionLocalProvider(LocalRoutineFlowColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RoutineFlowTypography,
            shapes = RoutineFlowShapes,
            content = content
        )
    }
}

object RoutineFlowThemeTokens {
    val extraColors: RoutineFlowExtraColors
        @Composable get() = LocalRoutineFlowColors.current
}
