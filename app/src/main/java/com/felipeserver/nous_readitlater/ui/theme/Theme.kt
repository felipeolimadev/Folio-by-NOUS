package com.felipeserver.nous_readitlater.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.felipeserver.nous_readitlater.ui.components.LocalReaderGlassStyle
import com.felipeserver.nous_readitlater.ui.components.ReaderGlassStyle

@Composable
fun NOUSReadItLaterTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    glass: ReaderGlassStyle = ReaderGlassStyle(),
    content: @Composable () -> Unit,
) {
    ProvideReaderPalette(darkTheme) {
        val colorScheme = if (darkTheme) {
            darkColorScheme(
                primary = ReaderColors.Olive,
                onPrimary = Color(0xFF252922),
                secondary = ReaderColors.Clay,
                background = ReaderColors.Canvas,
                onBackground = ReaderColors.Ink,
                surface = ReaderColors.Surface,
                onSurface = ReaderColors.Ink,
                surfaceVariant = ReaderColors.Muted,
                onSurfaceVariant = ReaderColors.Secondary,
                outline = ReaderColors.Border,
            )
        } else {
            lightColorScheme(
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
        }
        CompositionLocalProvider(LocalReaderGlassStyle provides glass) {
            MaterialTheme(
                colorScheme = colorScheme,
                typography = ReaderTypography,
                content = content,
            )
        }
    }
}

private val ReaderTypography = Typography(
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-.7).sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-.5).sp),
    headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 24.sp, lineHeight = 30.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 20.sp, lineHeight = 27.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = .2.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 16.sp, letterSpacing = .25.sp),
)

@androidx.compose.ui.tooling.preview.Preview(name = "NOUS theme", showBackground = true)
@Composable
private fun NOUSThemePreview() {
    NOUSReadItLaterTheme {
        androidx.compose.material3.Surface {
            androidx.compose.material3.Text("NOUS · Ler depois")
        }
    }
}
