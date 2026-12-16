package com.felipeserver.nous_readitlater.data

import java.net.URI

enum class SourceKind(val storedValue: String) {
    LINK("link"),
    TEXT("text"),
}

enum class ProcessorId(val storedValue: String, val displayName: String) {
    KLEAD("klead", "Klead"),
    READABILITY_XBERG("readability4k_xberg", "Readability4K + Xberg"),
}

data class SharedInput(
    val kind: SourceKind,
    val value: String,
    val url: String? = null,
)

object SharedInputParser {
    private val webUrl = Regex("https?://[^\\s<>\\\"']+", RegexOption.IGNORE_CASE)

    fun parse(raw: String?): SharedInput? {
        val text = raw?.trim()?.takeIf(String::isNotEmpty) ?: return null
        // Prefer a complete shared URL, including punctuation that may
        // belong to a signed query, fragment or path. In surrounding prose,
        // preserve a valid token; strip closing punctuation only to recover
        // a token that would otherwise be syntactically invalid.
        val url = validatedHttpUrl(text) ?: webUrl.find(text)?.value?.let { candidate ->
            validatedHttpUrl(candidate)
                ?: validatedHttpUrl(candidate.trimEnd('.', ',', ';', ')', ']', '}', '!'))
        }
        return if (url != null) {
            SharedInput(SourceKind.LINK, text, url)
        } else {
            SharedInput(SourceKind.TEXT, text)
        }
    }

    fun validatedHttpUrl(value: String): String? = runCatching {
        val uri = URI(value)
        val scheme = uri.scheme?.lowercase()
        if (scheme !in setOf("http", "https") || uri.host.isNullOrBlank() || uri.rawUserInfo != null ||
            (uri.port != -1 && uri.port !in 1..65535)) {
            return null
        }
        uri.toASCIIString()
    }.getOrNull()
}

data class ProcessingOutput(
    val markdown: String,
    val title: String? = null,
    val author: String? = null,
    val excerpt: String? = null,
    val warnings: List<String> = emptyList(),
)

data class SavedArticle(
    val id: String,
    val url: String?,
    val title: String,
    val author: String?,
    val excerpt: String?,
    val sourceKind: SourceKind,
    val snapshotFile: String?,
    val primaryMarkdown: String,
    val primaryProcessor: String?,
    val createdAt: Long,
    val error: String?,
    val archivedAt: Long? = null,
    val isRead: Boolean = false,
    val readProgress: Float = 0f,
    val lastOpenedAt: Long? = null,
)

internal fun selectContinueReadingArticle(articles: List<SavedArticle>): SavedArticle? = articles
    .asSequence()
    .filter { !it.isRead && it.archivedAt == null && it.readProgress < 1f }
    .maxWithOrNull(compareBy<SavedArticle> { it.lastOpenedAt }.thenBy { it.createdAt })

/** A durable, account-scoped article operation ready for transport. Values are JSON scalars or null. */
data class SyncChange(
    val articleId: String,
    val operationId: String,
    val revision: Long,
    val fields: Map<String, String?>,
)

data class SavedProcessingResult(
    val articleId: String,
    val processorId: String,
    val processorVersion: String,
    val markdown: String?,
    val title: String?,
    val author: String?,
    val excerpt: String?,
    val warnings: List<String>,
    val lastError: String?,
    val updatedAt: Long,
)

data class ArticleDetails(
    val article: SavedArticle,
    val results: List<SavedProcessingResult>,
)
