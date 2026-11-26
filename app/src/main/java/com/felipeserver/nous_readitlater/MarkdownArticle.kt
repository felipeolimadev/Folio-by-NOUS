package com.felipeserver.nous_readitlater

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.swmansion.enriched.markdown.compose.EnrichedMarkdownText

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
                modifier = modifier.testTag("markdown-renderer-enriched"),
                onLinkClick = { rawUrl -> safeUriHandler.openUri(rawUrl) },
            )

            MarkdownRenderer.MIKEPENZ -> {
                val markdownState = rememberMarkdownState(markdown, retainState = true)
                Markdown(
                    markdownState,
                    modifier = modifier.testTag("markdown-renderer-mikepenz"),
                    imageTransformer = Coil3ImageTransformerImpl,
                    loading = { loadingModifier ->
                        Box(loadingModifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    },
                    error = { errorModifier ->
                        Text(
                            text = "Falha ao renderizar o Markdown.",
                            color = MaterialTheme.colorScheme.error,
                            modifier = errorModifier,
                        )
                    },
                )
            }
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
