package com.felipeserver.nous_readitlater.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class ReaderPalette(
    val Canvas: Color,
    val Surface: Color,
    val Muted: Color,
    val Ink: Color,
    val Secondary: Color,
    val Tertiary: Color,
    val Olive: Color,
    val OliveSoft: Color,
    val Clay: Color,
    val Border: Color,
    val Offline: Color,
    val OfflineSoft: Color,
    // Liquid Glass tokens (see docs/design plan P0.6). Alpha is baked into each color.
    val GlassVeil: Color,
    val GlassVeilDense: Color,
    val GlassHighlightTop: Color,
    val GlassHighlightBottom: Color,
    val GlassInnerTop: Color,
    val GlassShadow: Color,
    val GlassScrim: Color,
    val GlassAccent: Color,
)

private val LightPalette = ReaderPalette(
    Canvas = Color(0xFFF4F1E9), Surface = Color(0xFFFBF9F4), Muted = Color(0xFFECE9E0),
    Ink = Color(0xFF252922), Secondary = Color(0xFF64675F), Tertiary = Color(0xFF5C5E56),
    Olive = Color(0xFF58664C), OliveSoft = Color(0xFFE4E8DB), Clay = Color(0xFF944E37),
    Border = Color(0xFFDFDDD4), Offline = Color(0xFF536B53), OfflineSoft = Color(0xFFE5EBE1),
    GlassVeil = Color(0xFFFBF9F4).copy(alpha = 0.68f),
    GlassVeilDense = Color(0xFFFBF9F4).copy(alpha = 0.88f),
    GlassHighlightTop = Color.White.copy(alpha = 0.88f),
    GlassHighlightBottom = Color(0xFFDFDDD4).copy(alpha = 0.78f),
    GlassInnerTop = Color.White.copy(alpha = 0.45f),
    GlassShadow = Color.Black.copy(alpha = 0.08f),
    GlassScrim = Color.Black.copy(alpha = 0.20f),
    GlassAccent = Color(0xFFE4E8DB).copy(alpha = 0.30f),
)

private val DarkPalette = ReaderPalette(
    Canvas = Color(0xFF20231E), Surface = Color(0xFF292D26), Muted = Color(0xFF32372F),
    Ink = Color(0xFFF0EBDD), Secondary = Color(0xFFC1C2B7), Tertiary = Color(0xFFA4A69B),
    Olive = Color(0xFFB8C99F), OliveSoft = Color(0xFF3B4634), Clay = Color(0xFFE2A087),
    Border = Color(0xFF484D43), Offline = Color(0xFFB5CBAF), OfflineSoft = Color(0xFF354238),
    GlassVeil = Color(0xFF1E211C).copy(alpha = 0.58f),
    GlassVeilDense = Color(0xFF1E211C).copy(alpha = 0.80f),
    GlassHighlightTop = Color.White.copy(alpha = 0.22f),
    GlassHighlightBottom = Color(0xFF484D43).copy(alpha = 0.78f),
    GlassInnerTop = Color.White.copy(alpha = 0.10f),
    GlassShadow = Color.Black.copy(alpha = 0.30f),
    GlassScrim = Color.Black.copy(alpha = 0.40f),
    GlassAccent = Color(0xFF3B4634).copy(alpha = 0.40f),
)

private val LocalReaderPalette = staticCompositionLocalOf { LightPalette }

object ReaderColors {
    val Canvas @Composable get() = LocalReaderPalette.current.Canvas
    val Surface @Composable get() = LocalReaderPalette.current.Surface
    val Muted @Composable get() = LocalReaderPalette.current.Muted
    val Ink @Composable get() = LocalReaderPalette.current.Ink
    val Secondary @Composable get() = LocalReaderPalette.current.Secondary
    val Tertiary @Composable get() = LocalReaderPalette.current.Tertiary
    val Olive @Composable get() = LocalReaderPalette.current.Olive
    val OliveSoft @Composable get() = LocalReaderPalette.current.OliveSoft
    val Clay @Composable get() = LocalReaderPalette.current.Clay
    val Border @Composable get() = LocalReaderPalette.current.Border
    val Offline @Composable get() = LocalReaderPalette.current.Offline
    val OfflineSoft @Composable get() = LocalReaderPalette.current.OfflineSoft
    val GlassVeil @Composable get() = LocalReaderPalette.current.GlassVeil
    val GlassVeilDense @Composable get() = LocalReaderPalette.current.GlassVeilDense
    val GlassHighlightTop @Composable get() = LocalReaderPalette.current.GlassHighlightTop
    val GlassHighlightBottom @Composable get() = LocalReaderPalette.current.GlassHighlightBottom
    val GlassInnerTop @Composable get() = LocalReaderPalette.current.GlassInnerTop
    val GlassShadow @Composable get() = LocalReaderPalette.current.GlassShadow
    val GlassScrim @Composable get() = LocalReaderPalette.current.GlassScrim
    val GlassAccent @Composable get() = LocalReaderPalette.current.GlassAccent
}

@Composable
internal fun ProvideReaderPalette(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReaderPalette provides if (darkTheme) DarkPalette else LightPalette, content = content)
}
