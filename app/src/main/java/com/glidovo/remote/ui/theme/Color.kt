package com.glidovo.remote.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** Semantic colour tokens inspired by minimalist hardware control surfaces & Nothing OS. */
@Immutable
data class AppColors(
    val background: Color,
    val surface: Color,
    val surfaceHigh: Color,
    val surfaceHigher: Color,
    val outline: Color,
    val outlineStrong: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val success: Color = Color(0xFF36E58C),
    val warning: Color = Color(0xFFFBBF24),
    val danger: Color = Color(0xFFFF3131),
    val info: Color = Color(0xFFFFFFFF),
) {
    val accentSoft: Color get() = accent.copy(alpha = 0.16f)
    val accentFaint: Color get() = accent.copy(alpha = 0.08f)
}

private fun onAccentFor(accent: Color): Color {
    // High-contrast ink selection for Signal Red vs bright accents.
    val luminance = 0.299f * accent.red + 0.587f * accent.green + 0.114f * accent.blue
    return if (luminance > 0.52f) Color(0xFF070707) else Color(0xFFFFFFFF)
}

fun darkAppColors(accent: Color) = AppColors(
    background = Color(0xFF0A0A0A),
    surface = Color(0xFF141414),
    surfaceHigh = Color(0xFF1E1E1E),
    surfaceHigher = Color(0xFF282828),
    outline = Color(0xFF262626),
    outlineStrong = Color(0xFF3A3A3A),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFB3B3B3),
    textMuted = Color(0xFF737373),
    accent = accent,
    onAccent = onAccentFor(accent),
    info = Color(0xFFFFFFFF),
)

fun amoledAppColors(accent: Color) = AppColors(
    background = Color(0xFF000000),
    surface = Color(0xFF101010),
    surfaceHigh = Color(0xFF181818),
    surfaceHigher = Color(0xFF222222),
    outline = Color(0xFF292929),
    outlineStrong = Color(0xFF3A3A3A),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA0A0A0),
    textMuted = Color(0xFF757575),
    accent = accent,
    onAccent = onAccentFor(accent),
    info = Color(0xFFFFFFFF),
)

val LocalAppColors = staticCompositionLocalOf { amoledAppColors(Color(0xFFFF3131)) }

/** Background used before Compose draws (window, splash) and by screenshot tests. */
val DarkBackground = Color(0xFF000000)
