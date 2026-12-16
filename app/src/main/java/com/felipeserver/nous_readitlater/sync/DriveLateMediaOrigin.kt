package com.felipeserver.nous_readitlater.sync

import org.json.JSONObject
import java.io.File

/** Binding captured before fetching from the network. The base URL matters
 * independently of the Markdown stamp for relative image destinations. */
internal data class OfflineAcquisitionBinding(
    val accountId: String, val body: DriveBodyStamp, val baseUrl: String,
)

internal data class LateMediaOrigin(
    val body: DriveBodyStamp, val baseUrl: String, val reference: String,
    val mime: String, val imageHash: String,
) {
    init {
        require(baseUrl.isNotBlank() && baseUrl.length <= 8192)
        require(reference.isNotBlank() && reference.length <= 8192 && reference != SyncMediaStore.COVER_REF)
        require(Regex("[a-f0-9]{64}").matches(imageHash))
        require(Regex("image/[A-Za-z0-9!#$&^_.+*-]{1,100}", RegexOption.IGNORE_CASE).matches(mime))
    }

    fun identity(): String = lateMediaIdentity(body, reference, mime, imageHash)

    fun key(): String = offlineImageDigest(body.articleId.length.toString() + ":" + body.articleId + reference)

    fun matches(image: OfflineImageStore.Image): Boolean =
        image.file.name == imageHash && image.mimeType == mime
}

/** Separate metadata; no old mapping is automatically promoted to a
 * proven download. The current body and mapping must still be revalidated
 * by the publisher. One latest proof per article/reference/account. */
internal class DriveLateMediaOrigins(root: File, accountId: String) {
    private val directory = File(root, offlineImageDigest(accountId))
    fun record(origin: LateMediaOrigin) {
        val bytes = JSONObject().put("article", origin.body.articleId)
            .put("revision", origin.body.revision).put("operation", origin.body.operationId)
            .put("url", origin.baseUrl).put("ref", origin.reference)
            .put("mime", origin.mime).put("hash", origin.imageHash).toString().encodeToByteArray()
        require(bytes.size <= 64 * 1024)
        atomicOfflineImageWrite(File(directory, origin.key()), bytes)
    }

    fun page(after: String, limit: Int): List<String> {
        require(limit in 1..128 && (after.isEmpty() || HASH.matches(after)))
        return directory.listFiles().orEmpty().asSequence()
            .filter { it.isFile && HASH.matches(it.name) && it.name > after }
            .map { it.name }.sorted().take(limit).toList()
    }

    fun read(key: String): LateMediaOrigin? {
        require(HASH.matches(key))
        val file = File(directory, key)
        if (!file.isFile || file.length() !in 1L..65536L) return null
        return try {
            val doc = JSONObject(file.readText())
            LateMediaOrigin(DriveBodyStamp(doc.getString("article"), doc.getLong("revision"), doc.getString("operation")),
                doc.getString("url"), doc.getString("ref"), doc.getString("mime"), doc.getString("hash"))
                .takeIf { it.key() == key }
        } catch (_: Exception) { null }
    }

    private companion object {
        val HASH = Regex("[a-f0-9]{64}")
    }
}

internal data class OfflineAcquiredResult(val current: Boolean, val persistedSize: Long?, val proven: Boolean = false)
