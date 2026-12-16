package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Single in-flight transfer per account, owned by the serialized sync worker.
 * Store exact bytes and reserved IDs before sending anything to Drive.
 * A receipt is written before retiring the journal, making restart safe.
 * Does not claim account ownership of image bytes; the caller must prove it. */
internal class DriveLateMediaJournal(root: File, accountId: String) {
    private val directory = File(root, DriveV2Codec.hash(accountId.encodeToByteArray()))
    private val pending = File(directory, "pending")
    private val staging = File(directory, "staging")
    private val receipts = File(directory, "receipts")
    private val retired = File(directory, "retired")
    private val quarantine = File(directory, "quarantine")

    data class Entry(val descriptor: DriveLateImage, val descriptorId: String, val descriptorBytes: ByteArray, val pack: ByteArray, val reusePack: Boolean)

    fun published(descriptor: DriveLateImage): Boolean = publishedIdentity(descriptor.identity())

    fun publishedIdentity(key: String): Boolean {
        require(Regex("[a-f0-9]{64}").matches(key))
        val receipt = File(receipts, key)
        return receipt.isFile && receipt.length() == 64L && receipt.readText() == key
    }

    /** Only a single caller may stage/publish for an account at a time. */
    fun stage(descriptor: DriveLateImage, descriptorId: String, pack: ByteArray, reusePack: Boolean = false): Boolean {
        require(DriveV2Codec.validId(descriptorId) && descriptorId != descriptor.packId)
        if (published(descriptor)) return false
        check(!pending.exists()) { "Pending late-media transfer must be resumed first" }
        require(pack.size in 1..MAX_PACK_BYTES)
        require(DriveLateMediaCodec.verifiedBytes(descriptor, pack).isNotEmpty())
        check(staging.deleteRecursively())
        check(staging.mkdirs())
        val bytes = descriptor.encode()
        atomicOfflineImageWrite(File(staging, "descriptor.gz"), bytes)
        atomicOfflineImageWrite(File(staging, "pack.zip"), pack)
        atomicOfflineImageWrite(File(staging, "manifest.json"), JSONObject()
            .put("descriptorId", descriptorId).put("name", DriveLateMediaCodec.name(bytes)).put("reusePack", reusePack)
            .toString().encodeToByteArray())
        Files.move(staging.toPath(), pending.toPath(), StandardCopyOption.ATOMIC_MOVE)
        return true
    }

    fun load(): Entry? {
        if (!pending.exists()) return null
        require(pending.isDirectory)
        val manifestFile = File(pending, "manifest.json")
        require(manifestFile.length() in 1L..4096L)
        val manifest = JSONObject(manifestFile.readText())
        val descriptorId = manifest.getString("descriptorId")
        require(DriveV2Codec.validId(descriptorId))
        val descriptorFile = File(pending, "descriptor.gz")
        require(descriptorFile.length() in 1L..65536L)
        val bytes = descriptorFile.readBytes()
        val descriptor = validateEncoded { DriveLateMediaCodec.decode(manifest.getString("name"), bytes) }
        require(descriptorId != descriptor.packId)
        val packFile = File(pending, "pack.zip")
        require(packFile.length() in 1L..MAX_PACK_BYTES.toLong())
        val pack = packFile.readBytes()
        validateEncoded { require(DriveLateMediaCodec.verifiedBytes(descriptor, pack).isNotEmpty()) }
        return Entry(descriptor, descriptorId, bytes, pack, manifest.optBoolean("reusePack", false))
    }

    /** Decode only in-memory bytes here. A file read IOException is not
     * evidence of corruption and must not move the journal out of pending. */
    private inline fun <T> validateEncoded(block: () -> T): T =
        try { block() } catch (failure: java.io.IOException) {
            throw IllegalArgumentException("Invalid encoded late media", failure)
        }

    private fun isolateDamagedPending() {
        check(quarantine.isDirectory || quarantine.mkdirs() || quarantine.isDirectory)
        val destination = File(quarantine, java.util.UUID.randomUUID().toString())
        Files.move(pending.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    private fun loadForPublication(): Entry? =
        try { load() }
        catch (_: IllegalArgumentException) { isolateDamagedPending(); null }
        catch (_: org.json.JSONException) { isolateDamagedPending(); null }

    private fun retire() {
        check(retired.deleteRecursively())
        Files.move(pending.toPath(), retired.toPath(), StandardCopyOption.ATOMIC_MOVE)
        retired.deleteRecursively()
    }

    /** Revalidate before each network publication. An immutable pack already
     * sent before a body change is harmless without its descriptor. A body
     * change DURING a network request is handled by the receiver's gate. */
    suspend fun publish(
        drive: DriveSyncTransport,
        upload: suspend (String, String, String, ByteArray) -> Unit = { id, name, mime, bytes ->
            createOrVerify(drive, id, name, mime, bytes)
        },
        verifyExistingPack: suspend (String, ByteArray) -> Boolean = { id, bytes ->
            try { drive.get(id).contentEquals(bytes) }
            catch (failure: DriveApiException) {
                if (failure.statusCode == 404) false else throw failure
            }
        },
        association: suspend (DriveLateImage) -> LateMediaAssociation,
    ): LateMediaPublish {
        if (!pending.exists()) return LateMediaPublish.EMPTY
        currentCoroutineContext().ensureActive()
        val entry = loadForPublication() ?: return LateMediaPublish.RESELECT
        val descriptor = entry.descriptor
        if (published(descriptor)) {
            retire()
            return LateMediaPublish.PUBLISHED
        }
        suspend fun gate(): LateMediaPublish? {
            currentCoroutineContext().ensureActive()
            return when (association(descriptor)) {
                LateMediaAssociation.CURRENT -> null
                LateMediaAssociation.SUPERSEDED -> { retire(); LateMediaPublish.SUPERSEDED }
                else -> LateMediaPublish.DEFERRED
            }
        }
        gate()?.let { return it }
        if (entry.reusePack) {
            if (!verifyExistingPack(descriptor.packId, entry.pack)) {
                // A previously existing object disappeared or changed.
                // Do not publish a broken descriptor or acknowledge the
                // origin. A later selection can reserve a fresh pack ID.
                retire()
                return LateMediaPublish.RESELECT
            }
        } else {
            upload(descriptor.packId, "folio-v2-pack-" + descriptor.packHash,
                "application/zip", entry.pack)
        }
        gate()?.let { return it }
        upload(entry.descriptorId, DriveLateMediaCodec.name(entry.descriptorBytes),
            "application/gzip", entry.descriptorBytes)
        // Successful remote create is durable even if the process exits
        // before receipt: replay uses the same IDs and verifies conflicts.
        currentCoroutineContext().ensureActive()
        val key = descriptor.identity()
        atomicOfflineImageWrite(File(receipts, key), key.encodeToByteArray())
        retire()
        return LateMediaPublish.PUBLISHED
    }

    private companion object {
        // A one-image ZIP contains at most a 20 MiB image plus compression
        // overhead. Do not allow a general V2 multi-image 64 MiB pack here.
        const val MAX_PACK_BYTES = 21 * 1024 * 1024
    }
}

internal enum class LateMediaPublish { EMPTY, PUBLISHED, SUPERSEDED, DEFERRED, RESELECT }
