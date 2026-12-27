package com.neel.UpQueer.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Dark Beetroot Palette (Signature QueerUp Vibe)
val BeetBackgroundDark = Color(0xFF16040B)
val BeetSurfaceDark = Color(0xFF240612)
val BeetSurfaceElevatedDark = Color(0xFF3B0B1E)
val BeetSurfaceContainerDark = Color(0xFF1D050E)
val BeetInputBgDark = Color(0xFF1A050D)
val BeetPrimary = Color(0xFF933957)
val BeetPrimaryBright = Color(0xFFC42158)
val BeetSecondary = Color(0xFF4A0C23)
val BeetAccentPink = Color(0xFFD9386A)
val BeetSoftPink = Color(0xFFF472B6)
val BeetTextPrimaryDark = Color(0xFFFDF2F5)
val BeetTextSecondaryDark = Color(0xCCFBCFE8)
val BeetBorderDark = Color(0x40D9386A)

// Light Rose Palette
val RoseBackgroundLight = Color(0xFFFDF2F5)
val RoseSurfaceLight = Color(0xFFFFFFFF)
val RoseSurfaceElevatedLight = Color(0xFFFCE7EE)
val RoseSurfaceContainerLight = Color(0xFFF9D8E4)
val RosePrimaryLight = Color(0xFF9E1946)
val RoseSecondaryLight = Color(0xFFF3C6D6)
val RoseTextPrimaryLight = Color(0xFF4A091F)
val RoseTextSecondaryLight = Color(0xFF7A1238)
val RoseBorderLight = Color(0x389E1946)

// Status & Semantic Colors
val StatusOnlineGreen = Color(0xFF34D399)
val StatusOfflineMuted = Color(0x55FDA4AF)
val VerifiedEmerald = Color(0xFF6EE7B7)
val AlertRoseError = Color(0xFFFB7185)
val UnreadBadgeBrightRed = Color(0xFFFF1744)

// Monochrome Black & White (B&W) Palette
val BwBackground = Color(0xFF000000)
val BwSurface = Color(0xFF000000)
val BwSurfaceCharcoal = Color(0xFF0A0A0A)
val BwSurfaceElevated = Color(0xFF141414)
val BwTextPrimary = Color(0xFFFFFFFF)
val BwTextSecondary = Color(0xFFB3B3B3)
val BwBorderHairline = Color(0xFF333333)
val BwBorderInactive = Color(0xFF444444)

fun monochromeAvatarBrush(index: Int): Brush {
    val shade = 0x16 + ((index.coerceIn(0, 6)) * 3)
    return Brush.linearGradient(
        colors = listOf(Color(shade, shade, shade), Color(0xFF050505))
    )
}

val AvatarGradients: List<List<Color>> = listOf(
    listOf(Color(0xFF9E1946), Color(0xFF4A091F)),
    listOf(Color(0xFFBE185D), Color(0xFF500724)),
    listOf(Color(0xFFDB2777), Color(0xFF701A75)),
    listOf(Color(0xFFE11D48), Color(0xFF881337)),
    listOf(Color(0xFF9D174D), Color(0xFF31102F)),
    listOf(Color(0xFFC026D3), Color(0xFF581C87)),
    listOf(Color(0xFFF43F5E), Color(0xFF9F1239))
)

fun avatarGradientBrush(index: Int): Brush {
    val pair = AvatarGradients[index.coerceIn(0, AvatarGradients.lastIndex)]
    return Brush.linearGradient(colors = pair)
}
