package com.felipeserver.nous_readitlater.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightScheme = lightColorScheme(
    primary = ReaderColors.Olive,
    onPrimary = ReaderColors.Surface,
    secondary = ReaderColors.Clay,
    background = ReaderColors.Canvas,
    onBackground = ReaderColors.Ink,
    surface = ReaderColors.Surface,
    onSurface = ReaderColors.Ink,
    surfaceVariant = ReaderColors.Muted,
    onSurfaceVariant = ReaderColors.Secondary,
    outline = ReaderColors.Border,
)

private val DarkScheme = darkColorScheme(
    primary = ColorTokens.NightOlive,
    onPrimary = ReaderColors.NightText,
    secondary = ColorTokens.NightClay,
    background = ReaderColors.Night,
    onBackground = ReaderColors.NightText,
    surface = ColorTokens.NightSurface,
    onSurface = ReaderColors.NightText,
    surfaceVariant = ColorTokens.NightMuted,
    onSurfaceVariant = ColorTokens.NightSecondary,
    outline = ColorTokens.NightBorder,
)

private object ColorTokens {
    val NightOlive = androidx.compose.ui.graphics.Color(0xFFB4C2A4)
    val NightClay = androidx.compose.ui.graphics.Color(0xFFE0A28A)
    val NightSurface = androidx.compose.ui.graphics.Color(0xFF2C3029)
    val NightMuted = androidx.compose.ui.graphics.Color(0xFF353930)
    val NightSecondary = androidx.compose.ui.graphics.Color(0xFFC0BFB5)
    val NightBorder = androidx.compose.ui.graphics.Color(0xFF474A42)
}

@Composable
fun NOUSReadItLaterTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = androidx.compose.material3.Typography(
            displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.7).sp),
            headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 30.sp),
            titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 27.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
            labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.3.sp),
        ),
        content = content,
    )
}
