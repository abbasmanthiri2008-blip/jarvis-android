package com.abbas.jarvis.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object JarvisColors {
    val Obsidian = Color(0xFF0B1017)
    val Surface = Color(0xFF121A26)
    val SurfaceElevated = Color(0xFF1A2433)
    val SurfaceBorder = Color(0xFF273448)
    val Cyan = Color(0xFF38BDF8)
    val Teal = Color(0xFF2DD4BF)
    val Emerald = Color(0xFF34D399)
    val Amber = Color(0xFFF59E0B)
    val Rose = Color(0xFFFB7185)
    val TextPrimary = Color(0xFFF1F5F9)
    val TextSecondary = Color(0xFF94A3B8)
    val TextMuted = Color(0xFF64748B)
    val UserBubble = Color(0xFF16324A)
    val JarvisBubble = Color(0xFF141E2C)
}

private val JarvisColorScheme = darkColorScheme(
    primary = JarvisColors.Cyan,
    onPrimary = Color(0xFF04131E),
    secondary = JarvisColors.Teal,
    onSecondary = Color(0xFF031A16),
    tertiary = JarvisColors.Amber,
    onTertiary = Color(0xFF1F1200),
    background = JarvisColors.Obsidian,
    onBackground = JarvisColors.TextPrimary,
    surface = JarvisColors.Surface,
    onSurface = JarvisColors.TextPrimary,
    surfaceVariant = JarvisColors.SurfaceElevated,
    onSurfaceVariant = JarvisColors.TextSecondary,
    error = JarvisColors.Rose,
    onError = Color(0xFF28060D),
    outline = JarvisColors.SurfaceBorder
)

private val JarvisTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleSmall = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    bodyMedium = TextStyle(
        fontSize = 14.5.sp,
        lineHeight = 21.sp,
        fontWeight = FontWeight.Normal
    ),
    bodySmall = TextStyle(
        fontSize = 12.5.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun JarvisTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        content = content
    )
}
