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

val CosmicBgDark = Color(0xFF050814)
val CosmicSurfaceDark = Color(0xFF0F1730)
val ElectricCyan = Color(0xFF38BDF8)
val NeonViolet = Color(0xFFA855F7)
val StarGold = Color(0xFFFBBF24)
val OverdueRose = Color(0xFFFB7185)
val PriorityAmber = Color(0xFFF59E0B)
val PriorityCrimson = Color(0xFFEF4444)

val PearlBgLight = Color(0xFFEEF3FC)
val PearlSurfaceLight = Color(0xFFFFFFFF)
val DeepCobalt = Color(0xFF2563EB)
val IndigoAccent = Color(0xFF7C3AED)

private val DarkColors = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = Color(0xFF041322),
    secondary = NeonViolet,
    onSecondary = Color.White,
    background = CosmicBgDark,
    onBackground = Color(0xFFF8FAFC),
    surface = CosmicSurfaceDark,
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1A2547),
    onSurfaceVariant = Color(0xFF94A3B8),
    error = OverdueRose,
    outline = Color(0xFF334155)
)

private val LightColors = lightColorScheme(
    primary = DeepCobalt,
    onPrimary = Color.White,
    secondary = IndigoAccent,
    onSecondary = Color.White,
    background = PearlBgLight,
    onBackground = Color(0xFF0F172A),
    surface = PearlSurfaceLight,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF475569),
    error = Color(0xFFDC2626),
    outline = Color(0xFFCBD5E1)
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.ExtraBold,
        letterSpacing = (-0.3).sp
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
