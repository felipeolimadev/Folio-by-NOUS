package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Account-scoped inbox of immutable descriptors. Persist their discovery
 * records before advancing the Drive cursor. Keep deferred/conflicting items for later
 * revalidation; completed items are durable receipts. One serialized caller. */
internal class DriveLateMediaInbox(root: File, accountId: String) {
    private val directory = File(root, DriveV2Codec.hash(accountId.encodeToByteArray()))
    private val pending = File(directory, "pending")
    private val completed = File(directory, "completed")
    private val rejected = File(directory, "rejected")
    private val discovered = File(directory, "discovered")

    /** Record the remote identity before acknowledging its changes page.
     * No descriptor network request is needed on the text cursor path. */
    fun discover(name: String, remoteId: String) {
        require(DriveV2Codec.validId(remoteId))
        require(name.startsWith(DriveLateMediaCodec.PREFIX) && HASH.matches(name.removePrefix(DriveLateMediaCodec.PREFIX)))
        if (known(name, remoteId)) return
        val file = File(discovered, rejectionKey(name, remoteId))
        val bytes = (remoteId + "\n" + name).encodeToByteArray()
        if (file.isFile && file.length() == bytes.size.toLong() && file.readBytes().contentEquals(bytes)) return
        atomicOfflineImageWrite(file, bytes)
    }

    fun discoveryPage(after: String, limit: Int): List<String> {
        require(limit in 1..128 && (after.isEmpty() || HASH.matches(after)))
        return keys(discovered, after, limit)
    }

    /** Durable handoff: only retire the discovery after the validated
     * descriptor or rejection marker has been committed to disk. */
    suspend fun fetchDiscovered(key: String, fetch: suspend (String) -> ByteArray) {
        require(HASH.matches(key))
        val file = File(discovered, key)
        if (!file.exists()) return
        require(file.isFile && file.length() in 1L..1024L)
        val fields = file.readLines()
        require(fields.size == 2)
        val (id, name) = fields
        require(DriveV2Codec.validId(id) && name.startsWith(DriveLateMediaCodec.PREFIX) &&
            HASH.matches(name.removePrefix(DriveLateMediaCodec.PREFIX)) && rejectionKey(name, id) == key)
        if (!known(name, id)) {
            currentCoroutineContext().ensureActive()
            val bytes = fetch(id)
            val valid = try {
                DriveLateMediaCodec.decode(name, bytes)
                true
            } catch (_: IllegalArgumentException) { false }
              catch (_: org.json.JSONException) { false }
              catch (_: java.io.IOException) { false }
            currentCoroutineContext().ensureActive()
            if (valid) enqueue(name, bytes) else quarantine(name, id)
        }
        check(file.delete())
    }

    fun enqueue(name: String, bytes: ByteArray): Boolean {
        DriveLateMediaCodec.decode(name, bytes)
        val key = name.removePrefix(DriveLateMediaCodec.PREFIX)
        val done = File(completed, key)
        val queued = File(pending, key)
        for (file in listOf(done, queued)) {
            if (file.exists()) {
                require(file.isFile)
                if (file.length() == bytes.size.toLong() && file.readBytes().contentEquals(bytes)) return false
                // The incoming object has already passed the exact filename
                // and codec checks. Replace only the damaged local record.
                atomicOfflineImageWrite(file, bytes)
                return true
            }
        }
        atomicOfflineImageWrite(queued, bytes)
        return true
    }

    /** Content-addressed filenames are immutable. Do not download an
     * already-verified descriptor again merely because a cursor is replayed. */
    fun known(name: String, remoteId: String): Boolean {
        val rejection = rejectionKey(name, remoteId)
        val marker = File(rejected, rejection)
        if (marker.isFile && marker.length() == 64L && marker.readText() == rejection) return true
        val key = name.removePrefix(DriveLateMediaCodec.PREFIX)
        if (!name.startsWith(DriveLateMediaCodec.PREFIX) || !HASH.matches(key)) return false
        return listOf(File(pending, key), File(completed, key)).any { file ->
            file.isFile && file.length() in 1L..65536L &&
                DriveLateMediaCodec.name(file.readBytes()) == name
        }
    }

    private fun rejectionKey(name: String, remoteId: String): String =
        DriveV2Codec.hash((remoteId.length.toString() + ":" + remoteId + name).encodeToByteArray())

    /** Record a malformed remote object without storing its untrusted body.
     * Scope rejection to object ID AND name, not the alleged checksum alone. */
    fun quarantine(name: String, remoteId: String) {
        val key = rejectionKey(name, remoteId)
        atomicOfflineImageWrite(File(rejected, key), key.encodeToByteArray())
    }

    /** Caller persists a cursor independent of the Drive changes cursor;
     * wrapping after a page allows future bodies and conflicts to be revisited
     * without starving subsequent descriptors. */
    fun page(after: String, limit: Int): List<String> {
        require(limit in 1..128)
        require(after.isEmpty() || HASH.matches(after))
        return keys(pending, after, limit)
    }

    fun completedPage(after: String, limit: Int): List<String> {
        require(limit in 1..128)
        require(after.isEmpty() || HASH.matches(after))
        return keys(completed, after, limit)
    }

    private fun keys(directory: File, after: String, limit: Int): List<String> =
        directory.listFiles().orEmpty().asSequence()
            .filter { it.isFile && HASH.matches(it.name) && it.name > after }
            .map { it.name }.sorted().take(limit).toList()

    /** Reconstruct a corrupt local descriptor from its content-addressed
     * name. Network and disk failures leave the original record available
     * for a later attempt, rather than discarding its recovery key. */
    suspend fun repairRecord(key: String, completedRecord: Boolean,
        fetch: suspend (String) -> ByteArray): Boolean {
        require(HASH.matches(key))
        val file = File(if (completedRecord) completed else pending, key)
        if (!file.exists()) return false
        check(file.isFile)
        val name = DriveLateMediaCodec.PREFIX + key
        if (file.length() in 1L..65536L) {
            val bytes = file.readBytes()
            // A valid immutable name also authenticates the original
            // descriptor content that enqueue previously decoded.
            if (DriveLateMediaCodec.name(bytes) == name) return false
        }
        currentCoroutineContext().ensureActive()
        val replacement = fetch(name)
        DriveLateMediaCodec.decode(name, replacement)
        currentCoroutineContext().ensureActive()
        atomicOfflineImageWrite(file, replacement)
        return true
    }

    /** Read a completed descriptor for maintenance without reopening it. */
    fun completedDescriptor(key: String): DriveLateImage? {
        require(HASH.matches(key))
        val file = File(completed, key)
        if (!file.exists()) return null
        require(file.isFile && file.length() in 1L..65536L)
        return DriveLateMediaCodec.decode(DriveLateMediaCodec.PREFIX + key, file.readBytes())
    }

    /** A receipt acknowledges processing, not permanent availability of
     * bytes. Reopen atomically only when Room says this descriptor still
     * belongs to the current body and needs repair or outranks a
     * verified fallback mapping. */
    suspend fun reopenIfNeeded(key: String, needsRepair: suspend (DriveLateImage) -> Boolean): Boolean {
        require(HASH.matches(key))
        currentCoroutineContext().ensureActive()
        val file = File(completed, key)
        if (!file.exists()) return false
        require(file.isFile && file.length() in 1L..65536L)
        val descriptor = DriveLateMediaCodec.decode(DriveLateMediaCodec.PREFIX + key, file.readBytes())
        if (!needsRepair(descriptor)) return false
        currentCoroutineContext().ensureActive()
        check(pending.isDirectory || pending.mkdirs() || pending.isDirectory)
        Files.move(file.toPath(), File(pending, key).toPath(), StandardCopyOption.ATOMIC_MOVE)
        return true
    }

    private fun finish(file: File) {
        check(completed.isDirectory || completed.mkdirs() || completed.isDirectory)
        Files.move(file.toPath(), File(completed, file.name).toPath(), StandardCopyOption.ATOMIC_MOVE)
    }

    suspend fun process(
        key: String,
        association: suspend (DriveLateImage) -> LateMediaAssociation,
        fetchPack: suspend (DriveLateImage) -> ByteArray,
        restore: suspend (DriveLateImage, ByteArray) -> LateMediaRestore,
    ): LateMediaReceive {
        require(HASH.matches(key))
        currentCoroutineContext().ensureActive()
        val file = File(pending, key)
        if (!file.exists()) return LateMediaReceive.EMPTY
        require(file.isFile && file.length() in 1L..65536L)
        val descriptor = DriveLateMediaCodec.decode(DriveLateMediaCodec.PREFIX + key, file.readBytes())
        when (association(descriptor)) {
            LateMediaAssociation.SUPERSEDED -> {
                finish(file)
                return LateMediaReceive.SUPERSEDED
            }
            LateMediaAssociation.CURRENT -> Unit
            else -> return LateMediaReceive.DEFERRED
        }
        val pack = fetchPack(descriptor)
        require(pack.size in 1..21 * 1024 * 1024)
        val bytes = DriveLateMediaCodec.verifiedBytes(descriptor, pack)
        currentCoroutineContext().ensureActive()
        // Restore must itself revalidate account and body in the transaction.
        return when (restore(descriptor, bytes)) {
            LateMediaRestore.STORED, LateMediaRestore.ALREADY_PRESENT -> {
                finish(file)
                LateMediaReceive.RESTORED
            }
            LateMediaRestore.SUPERSEDED -> {
                finish(file)
                LateMediaReceive.SUPERSEDED
            }
            LateMediaRestore.PREFERRED_LOCAL -> {
                finish(file)
                LateMediaReceive.PREFERRED_LOCAL
            }
            LateMediaRestore.LOCAL_CONFLICT -> LateMediaReceive.CONFLICT
            else -> LateMediaReceive.DEFERRED
        }
    }

    private companion object {
        val HASH = Regex("[a-f0-9]{64}")
    }
}

internal enum class LateMediaReceive { EMPTY, RESTORED, SUPERSEDED, PREFERRED_LOCAL, DEFERRED, CONFLICT }
