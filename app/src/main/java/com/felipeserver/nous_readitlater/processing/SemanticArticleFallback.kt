package com.felipeserver.nous_readitlater.processing

import com.fleeksoft.ksoup.Ksoup
import com.felipeserver.nous_readitlater.data.ProcessingOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Last resort for a failed static extraction. Only a single explicit semantic
 * container in the already downloaded HTML is eligible. No script execution,
 * additional requests, hidden JSON extraction or access-control bypass.
 */
internal object SemanticArticleFallback {
    private val restricted = Regex(
        """(?i)(?:"isAccessibleForFree"\s*:\s*(?:false|"false")|\b(?:paywall|metered-wall|subscription-wall|login-wall|registration-wall|consent-wall)\b)"""
    )
    private val hiddenStyle = Regex("""(?i)(?:display\s*:\s*none|visibility\s*:\s*hidden|content-visibility\s*:\s*hidden|opacity\s*:\s*0(?:\.0+)?\s*(?:[;!]|$))""")

    fun hasRestrictionMarkers(html: String): Boolean = restricted.containsMatchIn(html)

    fun scopedHtml(html: String, url: String): String? {
        // Conservatively decline even ambiguous restriction markers.
        if (restricted.containsMatchIn(html)) return null
        val doc = Ksoup.parse(html, url)
        if (doc.select("input[type=password], meta[http-equiv=refresh], iframe, [data-paywall], [data-requires-subscription]").isNotEmpty()) return null
        doc.select("script, style, template, noscript, nav, footer, aside, form, dialog, [hidden], [inert], [aria-hidden=true]").forEach { it.remove() }
        doc.select("[style]").filter { hiddenStyle.containsMatchIn(it.attr("style")) }.forEach { it.remove() }
        val articles = doc.select("article")
        val root = when {
            articles.size == 1 -> articles.singleOrNull() ?: return null
            articles.isNotEmpty() -> return null
            else -> doc.select("main, [role=main]").singleOrNull() ?: return null
        }
        val substantive = root.select("p, pre, table, blockquote")
        if (substantive.isEmpty() || root.text().length < 120) return null
        // Retain the original title without retaining scripts or metadata blobs.
        val title = doc.title().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        return "<!doctype html><html><head><title>$title</title></head><body>" +
            root.outerHtml() + "</body></html>"
    }
}

/** Preserve the primary extractor whenever it succeeds, including short articles. */
internal suspend fun extractWithSemanticFallback(
    html: String,
    url: String,
    extract: suspend (String, String) -> ProcessingOutput,
): ProcessingOutput {
    val failure = try {
        val output = extract(html, url)
        require(output.markdown.isNotBlank()) { "Klead não encontrou conteúdo para salvar." }
        return output
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (exception: Exception) {
        exception
    }
    val scoped = withContext(Dispatchers.Default) { SemanticArticleFallback.scopedHtml(html, url) } ?: throw failure
    val output = extract(scoped, url)
    require(output.markdown.isNotBlank()) { "Não foi possível extrair o conteúdo do artigo." }
    return output.copy(warnings = output.warnings + "Extração alternativa de conteúdo semântico estático.")
}
