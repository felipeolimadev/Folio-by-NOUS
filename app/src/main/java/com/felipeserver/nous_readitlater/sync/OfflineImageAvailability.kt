package com.felipeserver.nous_readitlater.sync

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Counts unique Markdown references backed by an integrity-checked,
 * persistent mapping. This is not a claim about HTML assets, image decoder
 * compatibility, or the transient Coil cache. Unknown is never complete. */
internal data class OfflineImageAvailability(
    val total: Int?,
    val persisted: Int,
    val retryableMissing: Int,
    val attemptFinished: Boolean,
) {
    val allPersisted: Boolean get() = total != null && total == persisted
}

internal fun assessOfflineImages(
    markdown: String,
    url: String?,
    attemptFinished: Boolean,
    isPersisted: (String) -> Boolean,
): OfflineImageAvailability {
    val references = retainedImageReferences(listOf(markdown))
        ?: return OfflineImageAvailability(null, 0, 0, attemptFinished)
    val missing = references.filterNot(isPersisted).toSet()
    // Match the worker's actual acquisition scope, including its limit
    // of 32 destinations. Do not promise retry of an unsupported scheme
    // or a reference beyond that bound.
    val eligible = url?.let { offlineImageReferences(markdown, it).take(32) }.orEmpty()
    return OfflineImageAvailability(
        total = references.size,
        persisted = references.size - missing.size,
        retryableMissing = eligible.count { it.original in missing },
        attemptFinished = attemptFinished,
    )
}

/** Disk hashing and parsing never run on the reader's UI thread. A stale
 * attempt marker cannot override actual integrity or a changed document. */
internal suspend fun inspectOfflineImages(
    context: Context, articleId: String, markdown: String, url: String?,
): OfflineImageAvailability = withContext(Dispatchers.IO) {
    val root = File(context.applicationContext.filesDir, "offline-images-v1")
    val store = OfflineImageStore(root)
    val attempts = OfflineImageAttempts(File(root, "attempts"))
    val finished = url != null && attempts.attempted(articleId, attempts.revision(url, markdown))
    assessOfflineImages(markdown, url, finished) { store.resolve(articleId, it) != null }
}
