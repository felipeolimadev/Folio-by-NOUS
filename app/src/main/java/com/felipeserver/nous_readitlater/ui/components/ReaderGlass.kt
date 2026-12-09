package com.felipeserver.nous_readitlater.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.felipeserver.nous_readitlater.ui.theme.ReaderColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

@Immutable
data class ReaderGlassStyle(
    val diffusion: Float = 0.72f,
    val refraction: Float = 0.35f,
)

@Immutable
internal data class ReaderGlassOverride(val enabled: Boolean? = null)

internal val LocalReduceTransparency = staticCompositionLocalOf { false }
internal val LocalReaderGlassStyle = staticCompositionLocalOf { ReaderGlassStyle() }
private val LocalReaderHazeState = staticCompositionLocalOf<HazeState?> { null }

@Composable
private fun glassEnabled() =
    !LocalReduceTransparency.current && !LocalInspectionMode.current && LocalView.current.isHardwareAccelerated

/** Captures just the screen underneath the floating controls. */
@Composable
internal fun ReaderGlassHost(
    modifier: Modifier = Modifier,
    background: @Composable BoxScope.() -> Unit,
    content: @Composable BoxScope.() -> Unit,
) {
    val state = if (glassEnabled()) rememberHazeState() else null
    Box(modifier) {
        Box(
            Modifier.fillMaxSize().then(if (state != null) Modifier.hazeSource(state) else Modifier),
            content = background,
        )
        CompositionLocalProvider(LocalReaderHazeState provides state) { content() }
    }
}

/** One profile for all app surfaces sampling the same Haze source. */
@Composable
internal fun readerGlassEffect(
    shape: Shape,
    glass: ReaderGlassOverride = ReaderGlassOverride(),
    enabledByDefault: Boolean = true,
    blurRadius: Dp? = null,
    refraction: Float? = null,
    refractionDisplacement: Dp? = null,
    tintAlpha: Float? = null,
): Modifier? {
    if (!(glass.enabled ?: enabledByDefault) || !glassEnabled()) return null
    val state = LocalReaderHazeState.current ?: return null
    val roundedShape = shape as? RoundedCornerShape ?: return null
    val settings = LocalReaderGlassStyle.current
    val strength = (refraction ?: settings.refraction).coerceIn(0f, 1f)
    val frost = blurRadius ?: (1f + settings.diffusion * 18f).dp
    val canvas = ReaderColors.Canvas
    val dark = canvas.luminance() < 0.5f
    val veil = ReaderColors.GlassVeil.copy(alpha = tintAlpha ?: (0.11f + settings.diffusion * 0.14f))
    val style = remember(roundedShape, canvas, veil, strength, frost, refractionDisplacement) {
        GlassStyle.regular.then {
            shape(roundedShape)
            backgroundColor(canvas)
            tint(veil)
            fallbackColor(veil)
            // Use the app palette when its theme differs from Android system appearance.
            whitePoint(if (dark) -0.23f else 0.55f)
            contrast(if (dark) -0.31f else 0f)
            ambientResponse(if (dark) 0.08f else 0.15f)
            specularIntensity(if (dark) 0.38f else 0.48f)
            chromaMultiplier(if (dark) 1.25f else 1.5f)
            rimHighlight(if (dark) 0.25f else 0.7f, 1.dp, 0f)
            optics(
                GlassOptics.regular.copy(
                    blurRadius = OpticalSizeValue.Fixed(frost),
                    refractionStrength = strength,
                    refractionDisplacement = refractionDisplacement ?: (strength * 34f).dp,
                ),
            )
            chromaticAberrationStrength(strength * 0.5f)
        }
    }
    return Modifier.hazeGlass(input = HazeInput.Sources(state), style = style)
}

@Composable
internal fun ReaderGlassLayer(
    modifier: Modifier = Modifier,
    shape: Shape,
    glass: ReaderGlassOverride = ReaderGlassOverride(),
    enabledByDefault: Boolean = false,
    fallbackColor: Color,
    content: @Composable BoxScope.(Boolean) -> Unit,
) {
    val effect = readerGlassEffect(shape, glass, enabledByDefault)
    Box(
        modifier = modifier.clip(shape).then(effect ?: Modifier.background(fallbackColor)),
        propagateMinConstraints = true,
    ) { content(effect != null) }
}

@Composable
internal fun ReaderGlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape,
    glass: ReaderGlassOverride = ReaderGlassOverride(),
    fallbackColor: Color = ReaderColors.Surface,
    content: @Composable BoxScope.() -> Unit,
) = ReaderGlassLayer(modifier, shape, glass, enabledByDefault = true, fallbackColor = fallbackColor) {
    content()
}
