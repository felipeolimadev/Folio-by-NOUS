package com.felipeserver.nous_readitlater.sync

import androidx.room.withTransaction
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import java.io.File
import java.nio.file.Files

/** Explicit deletion intent, not a guess based on unknown hashed folders.
 * Written before a Room deletion commits. A rolled-back or subsequently
 * restored article is protected by the live-row check during maintenance.
 * Keep the small markers so a delayed writer can be audited again. */
internal class OfflineMediaDeletionAudit(private val root: File) {
    fun record(articleId: String) {
        val bytes = articleId.toByteArray(Charsets.UTF_8)
        require(articleId.isNotBlank() && bytes.size <= MAX_ID_BYTES)
        atomicOfflineImageWrite(File(root, offlineImageDigest(articleId)), bytes)
    }

    fun page(after: String, limit: Int): List<String> {
        require(limit > 0)
        if (Files.isSymbolicLink(root.toPath())) return emptyList()
        return root.listFiles().orEmpty().asSequence()
            .filter { it.isFile && !Files.isSymbolicLink(it.toPath()) && HASH.matches(it.name) && it.name > after }
            .map { it.name }.sorted().take(limit).toList()
    }

    fun eligibleId(key: String, now: Long, graceMs: Long = DAY_MS): String? {
        require(graceMs >= 0)
        if (!HASH.matches(key) || Files.isSymbolicLink(root.toPath())) return null
        val marker = File(root, key)
        if (!marker.isFile || Files.isSymbolicLink(marker.toPath()) ||
            marker.length() !in 1L..MAX_ID_BYTES.toLong()) return null
        val modified = marker.lastModified()
        if (modified <= 0L || modified > now || now - modified < graceMs) return null
        val id = runCatching { marker.readText(Charsets.UTF_8) }.getOrNull() ?: return null
        return id.takeIf { it.isNotBlank() && offlineImageDigest(it) == key }
    }

    private companion object {
        const val MAX_ID_BYTES = 4096
        const val DAY_MS = 24L * 60 * 60 * 1000
        val HASH = Regex("[a-f0-9]{64}")
    }
}

internal suspend fun auditDeletedArticleMedia(
    database: ArticleDatabase, store: OfflineImageStore, articleId: String,
    now: Long = System.currentTimeMillis(), graceMs: Long = 24L * 60 * 60 * 1000,
): Int = database.withTransaction {
    // A live row or any pending operation (including another account)
    // is sufficient reason to retain every reference.
    if (database.articleDao().getArticle(articleId) != null ||
        database.syncDao().hasPendingArticleMedia(articleId)) return@withTransaction 0
    store.pruneArticleReferences(articleId, emptySet(), now, graceMs)
}
