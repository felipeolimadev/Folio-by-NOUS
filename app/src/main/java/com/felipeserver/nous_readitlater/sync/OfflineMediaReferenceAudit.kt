package com.felipeserver.nous_readitlater.sync

import androidx.room.withTransaction
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.model.parseMarkdown
import com.mikepenz.markdown.utils.resolveImageLink
import org.intellij.markdown.MarkdownElementTypes
import org.intellij.markdown.ast.ASTNode

/** Exact reference ownership, not just the downloadable HTTP subset.
 * An unresolved image or oversized audit is ambiguous: preserve everything. */
internal fun retainedImageReferences(bodies: List<String>): Set<String>? {
    if (bodies.sumOf { it.length.toLong() } > 500_000L) return null
    val retained = linkedSetOf<String>()
    for (body in bodies) {
        if ("![" !in body) continue
        val state = parseMarkdown(body) as? State.Success ?: return null
        val nodes = ArrayDeque<ASTNode>()
        nodes.add(state.node)
        while (nodes.isNotEmpty()) {
            val node = nodes.removeFirst()
            if (node.type == MarkdownElementTypes.IMAGE) {
                val ref = node.resolveImageLink(state.content, state.referenceLinkHandler)
                    ?.removePrefix("<")?.removeSuffix(">")?.takeIf(String::isNotBlank)
                    ?: return null
                retained.add(ref)
            } else node.children.asReversed().forEach(nodes::addFirst)
        }
    }
    return retained
}

/** Audit only live articles, one bounded transaction at a time. Room
 * serializes body/alternate/outbox changes until the index prune completes.
 * A late obsolete writer may leave a mapping for the next audit, but cannot
 * cause deletion of a reference in the current committed body. */
internal suspend fun auditLiveArticleMedia(
    database: ArticleDatabase, store: OfflineImageStore, articleId: String,
): Int {
    if (!store.hasArticleReferences(articleId)) return 0
    return database.withTransaction {
        val article = database.articleDao().getArticle(articleId) ?: return@withTransaction 0
        if (database.syncDao().hasPendingArticleMedia(articleId)) return@withTransaction 0
        val bodies = listOf(article.primaryMarkdown) + database.articleDao().offlineMediaAlternateBodies(articleId)
        val retained = retainedImageReferences(bodies) ?: return@withTransaction 0
        store.pruneArticleReferences(articleId, retained)
    }
}
