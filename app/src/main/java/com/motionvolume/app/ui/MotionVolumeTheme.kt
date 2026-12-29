package com.motionvolume.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object AppColors {
    val Background = Color(0xFF0E1116)
    val Surface = Color(0xFF161B24)
    val SurfaceElevated = Color(0xFF1E2633)
    val Border = Color(0xFF2B3547)
    val Amber = Color(0xFFF59E0B)
    val AmberDark = Color(0xFF452804)
    val Sky = Color(0xFF38BDF8)
    val Emerald = Color(0xFF34D399)
    val EmeraldDark = Color(0xFF064E3B)
    val Rose = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF3F6FA)
    val TextSecondary = Color(0xFF94A3B8)
}

private val MotionDarkColorScheme = darkColorScheme(
    primary = AppColors.Amber,
    onPrimary = Color(0xFF1A1100),
    secondary = AppColors.Sky,
    onSecondary = Color(0xFF041C2C),
    background = AppColors.Background,
    onBackground = AppColors.TextPrimary,
    surface = AppColors.Surface,
    onSurface = AppColors.TextPrimary,
    surfaceVariant = AppColors.SurfaceElevated,
    onSurfaceVariant = AppColors.TextSecondary,
    outline = AppColors.Border
)

@Composable
fun MotionVolumeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MotionDarkColorScheme,
        content = content
    )
}
