package com.felipeserver.nous.designsystem

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.isSystemInDarkTheme

@Composable
private fun lightScheme() = lightColorScheme(
    primary = NousColors.Olive,
    onPrimary = NousColors.Surface,
    secondary = NousColors.Clay,
    background = NousColors.Canvas,
    onBackground = NousColors.Ink,
    surface = NousColors.Surface,
    onSurface = NousColors.Ink,
    surfaceVariant = NousColors.Muted,
    onSurfaceVariant = NousColors.Secondary,
    outline = NousColors.Border,
)

@Composable
private fun darkScheme() = darkColorScheme(
    primary = NousColors.Olive,
    onPrimary = androidx.compose.ui.graphics.Color(0xFF252922),
    secondary = NousColors.Clay,
    background = NousColors.Canvas,
    onBackground = NousColors.Ink,
    surface = NousColors.Surface,
    onSurface = NousColors.Ink,
    surfaceVariant = NousColors.Muted,
    onSurfaceVariant = NousColors.Secondary,
    outline = NousColors.Border,
)

@Composable
fun NousTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    ProvideReaderPalette(darkTheme) {
      MaterialTheme(
        colorScheme = if (darkTheme) darkScheme() else lightScheme(),
        typography = androidx.compose.material3.Typography(
            displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.7).sp),
            headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.5).sp),
            headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Normal, fontSize = 24.sp, lineHeight = 30.sp),
            titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 27.sp),
            titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
            titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
            labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
            labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.25.sp),
        ),
        content = content,
      )
    }
}
