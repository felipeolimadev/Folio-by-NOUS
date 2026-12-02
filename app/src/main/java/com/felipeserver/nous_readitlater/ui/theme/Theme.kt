package com.felipeserver.nous_readitlater.ui.theme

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

@Composable
private fun darkScheme() = darkColorScheme(
    primary = androidx.compose.ui.graphics.Color(0xFFB8C99F),
    onPrimary = androidx.compose.ui.graphics.Color(0xFF252922),
    secondary = androidx.compose.ui.graphics.Color(0xFFE2A087),
    background = androidx.compose.ui.graphics.Color(0xFF20231E),
    onBackground = androidx.compose.ui.graphics.Color(0xFFF0EBDD),
    surface = androidx.compose.ui.graphics.Color(0xFF292D26),
    onSurface = androidx.compose.ui.graphics.Color(0xFFF0EBDD),
    surfaceVariant = androidx.compose.ui.graphics.Color(0xFF32372F),
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFC1C2B7),
    outline = androidx.compose.ui.graphics.Color(0xFF646B5C),
)

@Composable
fun NOUSReadItLaterTheme(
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
            bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
            bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
            labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = 0.2.sp),
            labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp, letterSpacing = 0.3.sp),
        ),
        content = content,
      )
    }
}

@androidx.compose.ui.tooling.preview.Preview(name = "NOUS theme", showBackground = true)
@Composable
private fun NOUSThemePreview() {
    NOUSReadItLaterTheme {
        androidx.compose.material3.Surface {
            androidx.compose.material3.Text("NOUS · Ler depois")
        }
    }
}
