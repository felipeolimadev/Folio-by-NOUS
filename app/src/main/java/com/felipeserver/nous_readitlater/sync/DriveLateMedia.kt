package com.felipeserver.nous_readitlater.sync

import org.json.JSONObject
import java.util.zip.GZIPInputStream

/** Independent immutable attachment to an existing body stamp. No operation
 * ID or revision is allocated for the attachment itself. The account is
 * implicit in its Drive appDataFolder and local account-scoped journal. */
internal data class DriveBodyStamp(
    val articleId: String,
    val revision: Long,
    val operationId: String,
) {
    init {
        require(DriveV2Codec.validId(articleId) && DriveV2Codec.validId(operationId))
        require(revision > 0L)
    }
}

/** Future bodies may arrive after their attachments. Never discard a
 * descriptor merely because the matching text has not arrived yet. */
internal enum class LateMediaAssociation { CURRENT, WAIT_FOR_BODY, SUPERSEDED, INACTIVE_ACCOUNT, UNVERIFIED }
internal enum class LateMediaRestore { STORED, ALREADY_PRESENT, PREFERRED_LOCAL, LOCAL_CONFLICT, WAIT_FOR_BODY, SUPERSEDED, INACTIVE_ACCOUNT, UNVERIFIED }

internal data class DriveLateImage(
    val body: DriveBodyStamp,
    val reference: String,
    val mime: String,
    val imageHash: String,
    val packHash: String,
    val packId: String,
) {
    init {
        require(reference.isNotBlank() && reference.length <= 8192 && reference != SyncMediaStore.COVER_REF)
        require(MIME.matches(mime))
        require(HASH.matches(imageHash) && HASH.matches(packHash))
        require(DriveV2Codec.validId(packId))
    }

    /** Transfer identity deliberately excludes the Drive object ID: the
     * same pack bytes may have been published with another reserved ID. */
    fun identity(): String = lateMediaIdentity(body, reference, mime, imageHash)

    fun accepts(current: DriveBodyStamp?, references: Set<String>?, deleted: Boolean): Boolean =
        !deleted && current == body && references?.contains(reference) == true

    fun encode(): ByteArray = DriveV2Codec.encode(JSONObject()
        .put("version", 2).put("kind", "late-image")
        .put("articleId", body.articleId).put("bodyRevision", body.revision)
        .put("bodyOperationId", body.operationId).put("ref", reference)
        .put("mime", mime).put("imageHash", imageHash)
        .put("packHash", packHash).put("packId", packId))

    private companion object {
        val HASH = Regex("[a-f0-9]{64}")
        val MIME = Regex("image/[A-Za-z0-9!#$&^_.+*-]{1,100}", RegexOption.IGNORE_CASE)
    }
}

internal fun lateMediaIdentity(body: DriveBodyStamp, reference: String, mime: String, imageHash: String): String =
    DriveV2Codec.hash(JSONObject().put("articleId", body.articleId).put("revision", body.revision)
        .put("operationId", body.operationId).put("ref", reference)
        .put("mime", mime).put("imageHash", imageHash).encodeStable())

private fun JSONObject.encodeStable(): ByteArray = toString().encodeToByteArray()

/** Separate prefix: V2 readers that know only segment/snapshot/pack
 * ignore these objects. Existing compaction never interprets them as edits.
 * Publication and reception are intentionally not wired in this change. */
internal object DriveLateMediaCodec {
    const val PREFIX = "folio-v2-late-image-"

    fun name(bytes: ByteArray): String = PREFIX + DriveV2Codec.hash(bytes)

    fun decode(name: String, bytes: ByteArray): DriveLateImage {
        require(bytes.size <= 64 * 1024)
        require(name == this.name(bytes))
        val doc = JSONObject(GZIPInputStream(bytes.inputStream()).use {
            DriveV2Codec.readBounded(it, 64 * 1024)
        }.decodeToString())
        require(doc.getInt("version") == 2 && doc.getString("kind") == "late-image")
        require(!doc.has("fields") && !doc.has("ops"))
        return DriveLateImage(
            DriveBodyStamp(doc.getString("articleId"), doc.getLong("bodyRevision"), doc.getString("bodyOperationId")),
            doc.getString("ref"), doc.getString("mime"), doc.getString("imageHash"),
            doc.getString("packHash"), doc.getString("packId"),
        )
    }

    fun verifiedBytes(descriptor: DriveLateImage, pack: ByteArray): ByteArray {
        require(pack.size in 1..21 * 1024 * 1024)
        require(DriveV2Codec.hash(pack) == descriptor.packHash)
        val images = DriveV2Codec.unpack(pack, maxTotalBytes = 20 * 1024 * 1024)
        require(images.size == 1)
        return requireNotNull(images[descriptor.imageHash]).also { require(it.isNotEmpty()) }
    }
}

/** Shared total ordering for conflict resolution and receipt repair. */
internal fun lateMediaPrecedes(leftHash: String, leftMime: String, rightHash: String, rightMime: String): Boolean =
    leftHash < rightHash || (leftHash == rightHash && leftMime < rightMime)
