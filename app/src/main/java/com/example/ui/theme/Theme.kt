package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val QueerUpDarkColorScheme = darkColorScheme(
    primary = BeetPrimary,
    onPrimary = Color.White,
    primaryContainer = BeetSecondary,
    onPrimaryContainer = BeetTextPrimaryDark,
    secondary = BeetAccentPink,
    onSecondary = Color.White,
    secondaryContainer = BeetSurfaceElevatedDark,
    onSecondaryContainer = BeetTextPrimaryDark,
    tertiary = BeetSoftPink,
    onTertiary = BeetBackgroundDark,
    background = BeetBackgroundDark,
    onBackground = BeetTextPrimaryDark,
    surface = BeetSurfaceDark,
    onSurface = BeetTextPrimaryDark,
    surfaceVariant = BeetSurfaceElevatedDark,
    onSurfaceVariant = BeetTextSecondaryDark,
    surfaceContainerLowest = BeetInputBgDark,
    surfaceContainerLow = BeetSurfaceContainerDark,
    surfaceContainer = BeetSurfaceDark,
    surfaceContainerHigh = BeetSurfaceElevatedDark,
    outline = BeetBorderDark,
    outlineVariant = Color(0x28F472B6),
    error = AlertRoseError,
    onError = Color.White
)

private val QueerUpLightColorScheme = lightColorScheme(
    primary = RosePrimaryLight,
    onPrimary = Color.White,
    primaryContainer = RoseSecondaryLight,
    onPrimaryContainer = RoseTextPrimaryLight,
    secondary = BeetAccentPink,
    onSecondary = Color.White,
    secondaryContainer = RoseSurfaceElevatedLight,
    onSecondaryContainer = RoseTextPrimaryLight,
    tertiary = BeetPrimaryBright,
    onTertiary = Color.White,
    background = RoseBackgroundLight,
    onBackground = RoseTextPrimaryLight,
    surface = RoseSurfaceLight,
    onSurface = RoseTextPrimaryLight,
    surfaceVariant = RoseSurfaceElevatedLight,
    onSurfaceVariant = RoseTextSecondaryLight,
    surfaceContainerLowest = RoseSurfaceLight,
    surfaceContainerLow = RoseBackgroundLight,
    surfaceContainer = RoseSurfaceElevatedLight,
    surfaceContainerHigh = RoseSurfaceContainerLight,
    outline = RoseBorderLight,
    outlineVariant = Color(0x229E1946),
    error = Color(0xFFBE123C),
    onError = Color.White
)

val QueerUpShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun QueerUpTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) QueerUpDarkColorScheme else QueerUpLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = QueerUpTypography,
        shapes = QueerUpShapes,
        content = content
    )
}
