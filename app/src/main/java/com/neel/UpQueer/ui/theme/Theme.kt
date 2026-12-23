package com.neel.UpQueer.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.neel.UpQueer.data.ThemeMode

val LocalIsMonochromeTheme = staticCompositionLocalOf { false }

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

private val QueerUpBwColorScheme = darkColorScheme(
    primary = BwTextPrimary,
    onPrimary = BwBackground,
    primaryContainer = BwTextPrimary,
    onPrimaryContainer = BwBackground,
    secondary = BwTextPrimary,
    onSecondary = BwBackground,
    secondaryContainer = BwTextPrimary,
    onSecondaryContainer = BwBackground,
    tertiary = BwTextPrimary,
    onTertiary = BwBackground,
    background = BwBackground,
    onBackground = BwTextPrimary,
    surface = BwSurface,
    onSurface = BwTextPrimary,
    surfaceVariant = BwSurfaceElevated,
    onSurfaceVariant = BwTextSecondary,
    surfaceContainerLowest = BwBackground,
    surfaceContainerLow = BwSurfaceCharcoal,
    surfaceContainer = BwSurface,
    surfaceContainerHigh = BwSurfaceElevated,
    outline = BwBorderHairline,
    outlineVariant = BwBorderInactive,
    error = BwTextPrimary,
    onError = BwBackground,
    errorContainer = BwSurfaceElevated,
    onErrorContainer = BwTextPrimary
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
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isLight = themeMode == ThemeMode.LIGHT
    val isBw = themeMode == ThemeMode.BW
    val colorScheme = when (themeMode) {
        ThemeMode.DARK -> QueerUpDarkColorScheme
        ThemeMode.LIGHT -> QueerUpLightColorScheme
        ThemeMode.BW -> QueerUpBwColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = isLight
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = isLight
            }
        }
    }

    CompositionLocalProvider(LocalIsMonochromeTheme provides isBw) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = QueerUpTypography,
            shapes = QueerUpShapes,
            content = content
        )
    }
}
