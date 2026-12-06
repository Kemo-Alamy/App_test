package com.tasks3d.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Dark Mode: Matte Black & Slate Gray
val CharcoalBgDark = Color(0xFF121316)
val SlateSurfaceDark = Color(0xFF1E2026)
val SlateAccentDark = Color(0xFFD4A373)
val SlateSecondaryDark = Color(0xFF8E95A5)

// Light Mode: Calm Café & Warm Cream
val CafeBgLight = Color(0xFFF5EFE6)
val CafeSurfaceLight = Color(0xFFFFFDF9)
val CafeMocha = Color(0xFF8B5E3C)
val CafeLatte = Color(0xFFB08968)

val StarGold = Color(0xFFEAB308)
val PriorityAmber = Color(0xFFF59E0B)
val PriorityCrimson = Color(0xFFEF4444)

private val DarkColors = darkColorScheme(
    primary = SlateAccentDark,
    onPrimary = Color(0xFF161310),
    secondary = SlateSecondaryDark,
    onSecondary = Color(0xFF121316),
    background = CharcoalBgDark,
    onBackground = Color(0xFFF3F4F6),
    surface = SlateSurfaceDark,
    onSurface = Color(0xFFF3F4F6),
    surfaceVariant = Color(0xFF2A2D35),
    onSurfaceVariant = Color(0xFFA1A8B8),
    error = Color(0xFFF87171),
    outline = Color(0xFF3A3F4B)
)

private val LightColors = lightColorScheme(
    primary = CafeMocha,
    onPrimary = Color.White,
    secondary = CafeLatte,
    onSecondary = Color.White,
    background = CafeBgLight,
    onBackground = Color(0xFF2C221E),
    surface = CafeSurfaceLight,
    onSurface = Color(0xFF2C221E),
    surfaceVariant = Color(0xFFEAE0D5),
    onSurfaceVariant = Color(0xFF786B63),
    error = Color(0xFFDC2626),
    outline = Color(0xFFD6C8B8)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyMedium = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold
    )
)

@Composable
fun Tasks3DTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
