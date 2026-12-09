package com.felipeserver.nous_readitlater.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private data class ReaderPalette(
    val canvas: Color, val surface: Color, val muted: Color, val ink: Color,
    val secondary: Color, val tertiary: Color, val olive: Color, val oliveSoft: Color,
    val clay: Color, val border: Color, val offline: Color, val offlineSoft: Color,
    val glassVeil: Color, val glassVeilDense: Color, val glassHighlightTop: Color,
    val glassHighlightBottom: Color, val glassInnerTop: Color, val glassShadow: Color,
    val glassScrim: Color, val glassAccent: Color,
)

private val LightPalette = ReaderPalette(
    Color(0xFFF4F1E9), Color(0xFFFBF9F4), Color(0xFFECE9E0), Color(0xFF252922),
    Color(0xFF64675F), Color(0xFF5C5E56), Color(0xFF58664C), Color(0xFFE4E8DB),
    Color(0xFF944E37), Color(0xFFDFDDD4), Color(0xFF536B53), Color(0xFFE5EBE1),
    Color(0xFFFBF9F4).copy(alpha = .68f), Color(0xFFFBF9F4).copy(alpha = .88f),
    Color.White.copy(alpha = .88f), Color(0xFFDFDDD4).copy(alpha = .78f),
    Color.White.copy(alpha = .45f), Color.Black.copy(alpha = .08f),
    Color.Black.copy(alpha = .20f), Color(0xFFE4E8DB).copy(alpha = .30f),
)

private val DarkPalette = ReaderPalette(
    Color(0xFF20231E), Color(0xFF292D26), Color(0xFF32372F), Color(0xFFF0EBDD),
    Color(0xFFC1C2B7), Color(0xFFA4A69B), Color(0xFFB8C99F), Color(0xFF3B4634),
    Color(0xFFE2A087), Color(0xFF484D43), Color(0xFFB5CBAF), Color(0xFF354238),
    Color(0xFF32372F).copy(alpha = .58f), Color(0xFF32372F).copy(alpha = .80f),
    Color.White.copy(alpha = .22f), Color(0xFF484D43).copy(alpha = .78f),
    Color.White.copy(alpha = .10f), Color.Black.copy(alpha = .30f),
    Color.Black.copy(alpha = .40f), Color(0xFF3B4634).copy(alpha = .40f),
)

private val LocalReaderPalette = staticCompositionLocalOf { LightPalette }

object ReaderColors {
    val Canvas @Composable get() = LocalReaderPalette.current.canvas
    val Surface @Composable get() = LocalReaderPalette.current.surface
    val Muted @Composable get() = LocalReaderPalette.current.muted
    val Ink @Composable get() = LocalReaderPalette.current.ink
    val Secondary @Composable get() = LocalReaderPalette.current.secondary
    val Tertiary @Composable get() = LocalReaderPalette.current.tertiary
    val Olive @Composable get() = LocalReaderPalette.current.olive
    val OliveSoft @Composable get() = LocalReaderPalette.current.oliveSoft
    val Clay @Composable get() = LocalReaderPalette.current.clay
    val Border @Composable get() = LocalReaderPalette.current.border
    val Offline @Composable get() = LocalReaderPalette.current.offline
    val OfflineSoft @Composable get() = LocalReaderPalette.current.offlineSoft
    val GlassVeil @Composable get() = LocalReaderPalette.current.glassVeil
    val GlassVeilDense @Composable get() = LocalReaderPalette.current.glassVeilDense
    val GlassHighlightTop @Composable get() = LocalReaderPalette.current.glassHighlightTop
    val GlassHighlightBottom @Composable get() = LocalReaderPalette.current.glassHighlightBottom
    val GlassInnerTop @Composable get() = LocalReaderPalette.current.glassInnerTop
    val GlassShadow @Composable get() = LocalReaderPalette.current.glassShadow
    val GlassScrim @Composable get() = LocalReaderPalette.current.glassScrim
    val GlassAccent @Composable get() = LocalReaderPalette.current.glassAccent
}

@Composable
internal fun ProvideReaderPalette(darkTheme: Boolean, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalReaderPalette provides if (darkTheme) DarkPalette else LightPalette, content = content)
}
