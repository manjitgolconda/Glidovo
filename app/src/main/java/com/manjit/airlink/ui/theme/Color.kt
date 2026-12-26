package com.manjit.airlink.ui.theme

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
    val info: Color = Color(0xFF60A5FA),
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
    textSecondary = Color(0xFF929292),
    textMuted = Color(0xFF6B6B6B),
    accent = accent,
    onAccent = onAccentFor(accent),
)

fun amoledAppColors(accent: Color) = AppColors(
    background = Color(0xFF000000),
    surface = Color(0xFF101010),
    surfaceHigh = Color(0xFF191919),
    surfaceHigher = Color(0xFF242424),
    outline = Color(0xFF222222),
    outlineStrong = Color(0xFF333333),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF929292),
    textMuted = Color(0xFF666666),
    accent = accent,
    onAccent = onAccentFor(accent),
)

val LocalAppColors = staticCompositionLocalOf { amoledAppColors(Color(0xFFFF3131)) }

/** Background used before Compose draws (window, splash) and by screenshot tests. */
val DarkBackground = Color(0xFF000000)
