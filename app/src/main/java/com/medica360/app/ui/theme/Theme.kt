package com.medica360.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Clinical Slate + Deep Teal (Day) & True AMOLED Black (3 AM Ward Rounds)
val TealPrimary = Color(0xFF0B5D56)
val TealAccent = Color(0xFF14877C)
val TealSoftLight = Color(0xFFE6F4F1)
val TealSoftDark = Color(0xFF0F2C29)

val SafeGreen = Color(0xFF157347)
val SafeGreenBgLight = Color(0xFFE9F7EF)
val SafeGreenBgDark = Color(0xFF0E2A1C)

val CautionAmber = Color(0xFFB45309)
val CautionAmberBgLight = Color(0xFFFEF3C7)
val CautionAmberBgDark = Color(0xFF2E2107)

val DangerRed = Color(0xFFB91C1C)
val DangerRedBgLight = Color(0xFFFEE2E2)
val DangerRedBgDark = Color(0xFF310F12)

private val LightClinicalScheme = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealSoftLight,
    onPrimaryContainer = Color(0xFF063A36),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    background = Color(0xFFF6F8F9),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFEBF0F2),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    error = DangerRed
)

private val AmoledDarkScheme = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF00201D),
    primaryContainer = TealSoftDark,
    onPrimaryContainer = Color(0xFFA7F3D0),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF0D1114),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF161D22),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF27323A),
    error = Color(0xFFF87171)
)

@Composable
fun Medica360Theme(
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) AmoledDarkScheme else LightClinicalScheme,
        content = content
    )
}
