package com.felipeserver.nous_readitlater

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import com.mikepenz.markdown.coil3.Coil3ImageTransformerImpl
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.rememberMarkdownState
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.swmansion.enriched.markdown.compose.EnrichedMarkdownText
import com.swmansion.enriched.markdown.compose.material3.rememberMaterialMarkdownStyle

internal enum class MarkdownRenderer(val storedValue: String, val label: String) {
    ENRICHED("enriched", "Enriched"),
    MIKEPENZ("mikepenz", "Compose MP");

    companion object {
        fun fromStoredValue(value: String): MarkdownRenderer =
            entries.firstOrNull { it.storedValue == value } ?: ENRICHED
    }
}

@Composable
internal fun MarkdownArticle(
    markdown: String,
    renderer: MarkdownRenderer,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val codeSurface = colorScheme.surfaceVariant
    val bodyTypography = MaterialTheme.typography.bodyLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 15.sp,
        lineHeight = 24.sp,
        color = colorScheme.onSurface,
    )
    val headingOneTypography = MaterialTheme.typography.headlineLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        color = colorScheme.onSurface,
    )
    val headingTwoTypography = MaterialTheme.typography.titleLarge.copy(
        fontFamily = FontFamily.SansSerif,
        fontSize = 20.sp,
        lineHeight = 27.sp,
        fontWeight = FontWeight.Medium,
        color = colorScheme.onSurface,
    )
    val headingThreeTypography = MaterialTheme.typography.titleMedium.copy(
        fontFamily = FontFamily.SansSerif,
        color = colorScheme.onSurface,
    )
    val headingFourTypography = MaterialTheme.typography.titleSmall.copy(
        fontFamily = FontFamily.SansSerif,
        color = colorScheme.onSurface,
    )
    val headingFiveTypography = bodyTypography.copy(fontWeight = FontWeight.SemiBold)
    val headingSixTypography = bodyTypography.copy(fontWeight = FontWeight.Medium)

    val materialMarkdownBase = rememberMaterialMarkdownStyle(colorScheme)
    val markdownStyle = materialMarkdownBase.merge {
        paragraph {
            fontSize = bodyTypography.fontSize
            fontFamily = bodyTypography.fontFamily
            fontWeight = bodyTypography.fontWeight
            lineHeight = bodyTypography.lineHeight
            color = colorScheme.onSurface
        }
        h1 {
            fontSize = headingOneTypography.fontSize
            fontFamily = headingOneTypography.fontFamily
            fontWeight = headingOneTypography.fontWeight
            lineHeight = headingOneTypography.lineHeight
            color = colorScheme.onSurface
        }
        h2 {
            fontSize = headingTwoTypography.fontSize
            fontFamily = headingTwoTypography.fontFamily
            fontWeight = headingTwoTypography.fontWeight
            lineHeight = headingTwoTypography.lineHeight
            color = colorScheme.onSurface
        }
        h3 {
            fontSize = headingThreeTypography.fontSize
            fontFamily = headingThreeTypography.fontFamily
            fontWeight = headingThreeTypography.fontWeight
            lineHeight = headingThreeTypography.lineHeight
            color = colorScheme.onSurface
        }
        h4 {
            fontSize = headingFourTypography.fontSize
            fontFamily = headingFourTypography.fontFamily
            fontWeight = headingFourTypography.fontWeight
            lineHeight = headingFourTypography.lineHeight
            color = colorScheme.onSurface
        }
        h5 {
            fontSize = headingFiveTypography.fontSize
            fontFamily = headingFiveTypography.fontFamily
            fontWeight = headingFiveTypography.fontWeight
            lineHeight = headingFiveTypography.lineHeight
            color = colorScheme.onSurface
        }
        h6 {
            fontSize = headingSixTypography.fontSize
            fontFamily = headingSixTypography.fontFamily
            fontWeight = headingSixTypography.fontWeight
            lineHeight = headingSixTypography.lineHeight
            color = colorScheme.onSurface
        }
        list {
            fontSize = bodyTypography.fontSize
            fontFamily = bodyTypography.fontFamily
            fontWeight = bodyTypography.fontWeight
            lineHeight = bodyTypography.lineHeight
            color = colorScheme.onSurface
            bulletColor = colorScheme.primary
            markerColor = colorScheme.primary
        }
        blockquote {
            fontSize = bodyTypography.fontSize
            fontFamily = bodyTypography.fontFamily
            lineHeight = bodyTypography.lineHeight
            color = colorScheme.onSurfaceVariant
            borderColor = colorScheme.primary
            backgroundColor = colorScheme.surfaceVariant
        }
        code {
            fontFamily = FontFamily.Monospace
            color = colorScheme.onSurface
            backgroundColor = codeSurface
            borderColor = colorScheme.outline
        }
        image {
            cornerRadius = 12.dp
        }
    }
    val safeUriHandler = SafeArticleUriHandler { rawUrl ->
        val uri = Uri.parse(rawUrl)
        if ((uri.scheme.equals("http", true) || uri.scheme.equals("https", true)) && !uri.host.isNullOrBlank()) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, uri))
            } catch (_: ActivityNotFoundException) {
                // An unavailable URL handler should not interrupt reading.
            }
        }
    }

    CompositionLocalProvider(LocalUriHandler provides safeUriHandler) {
        when (renderer) {
            MarkdownRenderer.ENRICHED -> EnrichedMarkdownText(
                markdown = markdown,
                style = markdownStyle,
                modifier = modifier.testTag("markdown-renderer-enriched"),
                onLinkClick = { rawUrl -> safeUriHandler.openUri(rawUrl) },
            )
            MarkdownRenderer.MIKEPENZ -> Markdown(
                markdownState = rememberMarkdownState(markdown, retainState = true),
                modifier = modifier.testTag("markdown-renderer-mikepenz"),
                imageTransformer = Coil3ImageTransformerImpl,
            )
        }
    }
}

private class SafeArticleUriHandler(
    private val openHttpUrl: (String) -> Unit,
) : UriHandler {
    override fun openUri(uri: String) {
        val parsed = Uri.parse(uri)
        if ((parsed.scheme.equals("http", true) || parsed.scheme.equals("https", true)) && !parsed.host.isNullOrBlank()) {
            openHttpUrl(uri)
        }
    }
}
