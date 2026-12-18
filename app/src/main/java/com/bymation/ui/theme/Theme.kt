package com.bymation.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.bymation.data.ThemeMode

@Immutable
data class ByColors(
    val isDark: Boolean,
    val bgTop: Color,
    val bgBottom: Color,
    val blobs: List<Color>,
    val text: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** Füllung für Inhaltskarten (über dem unscharfen Hintergrund). */
    val glassTint: Color,
    /** Füllung, falls das Gerät keine Echtzeit-Unschärfe kann (< Android 12). */
    val glassFallback: Color,
    /** Füllung für schwebende Bedienelemente (Tab-Leiste, Knöpfe, Sheets). */
    val chromeTint: Color,
    val chromeFallback: Color,
    val stroke: Color,
    val separator: Color,
    val fieldFill: Color,
    val indicator: Color,
    val accent: Color,
    val accentGradient: List<Color>,
    val onAccent: Color,
    val success: Color,
    val danger: Color,
    val warning: Color,
    val switchOn: Color,
    val switchOff: Color,
    val scrim: Color,
    val shadow: Color,
)

val DarkByColors = ByColors(
    isDark = true,
    bgTop = Color(0xFF080A1C),
    bgBottom = Color(0xFF140F2C),
    blobs = listOf(
        Color(0xFF4F46E5).copy(alpha = 0.62f),
        Color(0xFF06B6D4).copy(alpha = 0.42f),
        Color(0xFFC026D3).copy(alpha = 0.45f),
        Color(0xFFF97316).copy(alpha = 0.32f),
    ),
    text = Color.White,
    textSecondary = Color.White.copy(alpha = 0.66f),
    textTertiary = Color.White.copy(alpha = 0.42f),
    glassTint = Color.White.copy(alpha = 0.07f),
    glassFallback = Color(0xFF221F3D).copy(alpha = 0.62f),
    chromeTint = Color(0xFF121226).copy(alpha = 0.30f),
    chromeFallback = Color(0xFF1B1934).copy(alpha = 0.92f),
    stroke = Color.White.copy(alpha = 0.14f),
    separator = Color.White.copy(alpha = 0.08f),
    fieldFill = Color.White.copy(alpha = 0.07f),
    indicator = Color.White.copy(alpha = 0.16f),
    accent = Color(0xFF8E8CFF),
    accentGradient = listOf(Color(0xFF8B85FF), Color(0xFF5B4DF2)),
    onAccent = Color.White,
    success = Color(0xFF32D74B),
    danger = Color(0xFFFF5A52),
    warning = Color(0xFFFFC53D),
    switchOn = Color(0xFF34C759),
    switchOff = Color.White.copy(alpha = 0.16f),
    scrim = Color.Black.copy(alpha = 0.42f),
    shadow = Color.Black.copy(alpha = 0.30f),
)

val LightByColors = ByColors(
    isDark = false,
    bgTop = Color(0xFFEDF0FB),
    bgBottom = Color(0xFFF7F2FF),
    blobs = listOf(
        Color(0xFF818CF8).copy(alpha = 0.50f),
        Color(0xFF22D3EE).copy(alpha = 0.34f),
        Color(0xFFF0ABFC).copy(alpha = 0.50f),
        Color(0xFFFDBA74).copy(alpha = 0.45f),
    ),
    text = Color(0xFF0B0B1A),
    textSecondary = Color(0xFF3C3C43).copy(alpha = 0.70f),
    textTertiary = Color(0xFF3C3C43).copy(alpha = 0.45f),
    glassTint = Color.White.copy(alpha = 0.50f),
    glassFallback = Color.White.copy(alpha = 0.72f),
    chromeTint = Color.White.copy(alpha = 0.32f),
    chromeFallback = Color.White.copy(alpha = 0.90f),
    stroke = Color.White.copy(alpha = 0.80f),
    separator = Color.Black.copy(alpha = 0.07f),
    fieldFill = Color.Black.copy(alpha = 0.045f),
    indicator = Color.Black.copy(alpha = 0.07f),
    accent = Color(0xFF5552F0),
    accentGradient = listOf(Color(0xFF7C76FF), Color(0xFF4B3FE8)),
    onAccent = Color.White,
    success = Color(0xFF28B44A),
    danger = Color(0xFFE5352B),
    warning = Color(0xFFE09B00),
    switchOn = Color(0xFF34C759),
    switchOff = Color.Black.copy(alpha = 0.10f),
    scrim = Color.Black.copy(alpha = 0.22f),
    shadow = Color(0xFF2A2A60).copy(alpha = 0.16f),
)

val LocalByColors = staticCompositionLocalOf { DarkByColors }

object ByTheme {
    val colors: ByColors
        @Composable get() = LocalByColors.current
}

/** Farbverläufe für Kacheln – angelehnt an die Kurzbefehle-Palette. */
val TilePalette: List<Pair<Color, Color>> = listOf(
    Color(0xFF8A86FF) to Color(0xFF4E47E5),
    Color(0xFF5BBEFF) to Color(0xFF1E6BFF),
    Color(0xFF4FE3D3) to Color(0xFF0E9FB0),
    Color(0xFF74E38A) to Color(0xFF1FAE52),
    Color(0xFFFFD84D) to Color(0xFFFF9D0A),
    Color(0xFFFFA862) to Color(0xFFFF5A36),
    Color(0xFFFF7E86) to Color(0xFFE5304B),
    Color(0xFFFF8CCB) to Color(0xFFE23C8D),
    Color(0xFFC78FFF) to Color(0xFF8A3FFC),
    Color(0xFFA3ACBE) to Color(0xFF586176),
)

fun tileColors(index: Int): Pair<Color, Color> = TilePalette[Math.floorMod(index, TilePalette.size)]

fun tileBrush(index: Int): Brush {
    val (start, end) = tileColors(index)
    return Brush.linearGradient(listOf(start, end))
}

object ByType {
    val largeTitle = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.6).sp, lineHeight = 40.sp)
    val title = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, lineHeight = 30.sp)
    val title3 = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, lineHeight = 25.sp)
    val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp, lineHeight = 22.sp)
    val body = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.1).sp, lineHeight = 22.sp)
    val callout = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 20.sp)
    val subhead = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, lineHeight = 19.sp)
    val footnote = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Normal, lineHeight = 17.sp)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.6.sp, lineHeight = 16.sp)
    val tab = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.1.sp, lineHeight = 12.sp)
}

@Composable
fun isDarkTheme(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@Composable
fun ByMationTheme(dark: Boolean, content: @Composable () -> Unit) {
    val colors = if (dark) DarkByColors else LightByColors
    val scheme = if (dark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            surface = Color(0xFF17162C),
            onSurface = colors.text,
            surfaceContainerHighest = Color(0xFF26243F),
            background = colors.bgTop,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            surface = Color(0xFFF9F9FF),
            onSurface = colors.text,
            surfaceContainerHighest = Color(0xFFE9E8F6),
            background = colors.bgTop,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalByColors provides colors,
            LocalContentColor provides colors.text,
            content = content,
        )
    }
}
