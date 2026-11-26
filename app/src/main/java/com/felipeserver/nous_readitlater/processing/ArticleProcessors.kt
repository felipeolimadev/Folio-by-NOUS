package com.felipeserver.nous_readitlater.processing

import com.felipeserver.nous_readitlater.data.ProcessingOutput
import com.felipeserver.nous_readitlater.data.ProcessorId
import com.prof18.klead.Klead
import com.prof18.klead.KleadOptions
import com.prof18.klead.KleadOutput
import com.sermilion.readability4k.Readability4K
import io.xberg.android.HtmlToMarkdown

interface ArticleProcessor {
    val id: ProcessorId
    val version: String
    suspend fun process(html: String, sourceUrl: String): ProcessingOutput
}

class KleadProcessor : ArticleProcessor {
    override val id = ProcessorId.KLEAD
    override val version = "1.0.2"

    override suspend fun process(html: String, sourceUrl: String): ProcessingOutput {
        val result = Klead.parseHtml(
            html = html,
            url = sourceUrl,
            options = KleadOptions(outputs = setOf(KleadOutput.MARKDOWN)),
        )
        val markdown = result.content.requireMarkdown().trim()
        require(markdown.isNotBlank()) { "Klead não encontrou conteúdo para salvar." }
        return ProcessingOutput(
            markdown = markdown,
            title = result.metadata.title,
            author = result.metadata.author,
            excerpt = result.metadata.description,
        )
    }
}

class ReadabilityXbergProcessor : ArticleProcessor {
    override val id = ProcessorId.READABILITY_XBERG
    override val version = "readability4k-0.3.2+xberg-3.10.6"

    override suspend fun process(html: String, sourceUrl: String): ProcessingOutput {
        val article = Readability4K(sourceUrl, html).parseAsync()
        val extractedHtml = article.content?.takeIf(String::isNotBlank)
            ?: throw IllegalArgumentException("Readability4K não encontrou o artigo principal.")
        val conversion = HtmlToMarkdown.convert(extractedHtml)
        val markdown = conversion.content?.trim().orEmpty()
        require(markdown.isNotBlank()) { "Xberg não conseguiu converter o artigo para Markdown." }
        return ProcessingOutput(
            markdown = markdown,
            title = article.title,
            author = article.byline,
            excerpt = article.excerpt,
            warnings = conversion.warnings.map { it.message },
        )
    }
}
