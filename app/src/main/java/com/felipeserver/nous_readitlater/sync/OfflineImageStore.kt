package com.felipeserver.nous_readitlater.sync

import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/** Content-addressed persistent media. The reference is published only after
 * the bytes; shared blobs require a separate reference audit before reclamation. */
internal class OfflineImageStore(private val root: File) {
    data class Image(val file: File, val mimeType: String, val size: Long)
    private val blobs = File(root, "blobs")
    private val refs = File(root, "refs")

    fun hasReference(articleId: String, reference: String): Boolean =
        mapping(articleId, reference).isFile

    fun put(articleId: String, reference: String, mimeType: String, bytes: ByteArray) {
        require(articleId.isNotBlank() && reference.isNotBlank())
        require(MIME.matches(mimeType) && bytes.size in 1..MAX_IMAGE_BYTES)
        val digest = hash(bytes)
        val blob = File(blobs, digest)
        if (!valid(blob, digest, bytes.size.toLong())) atomicOfflineImageWrite(blob, bytes)
        val record = listOf("1", digest, bytes.size.toString(), mimeType).joinToString("\n")
        atomicOfflineImageWrite(mapping(articleId, reference), record.toByteArray(Charsets.UTF_8))
    }

    fun resolve(articleId: String, reference: String): Image? = runCatching {
        val index = mapping(articleId, reference)
        if (!index.isFile || index.length() !in 1L..512L) return null
        val fields = index.readLines(Charsets.UTF_8)
        if (fields.size != 4 || fields[0] != "1") return null
        val digest = fields[1]
        val size = fields[2].toLongOrNull() ?: return null
        val mime = fields[3]
        if (!HASH.matches(digest) || !MIME.matches(mime) || size !in 1L..MAX_IMAGE_BYTES.toLong()) return null
        val blob = File(blobs, digest)
        if (!valid(blob, digest, size)) return null
        Image(blob, mime, size)
    }.getOrNull()

    private fun mapping(articleId: String, reference: String): File =
        File(File(refs, hash(articleId.toByteArray(Charsets.UTF_8))), hash(reference.toByteArray(Charsets.UTF_8)))

    private fun valid(file: File, expected: String, size: Long): Boolean = runCatching {
        if (!file.isFile || file.length() != size || size !in 1L..MAX_IMAGE_BYTES.toLong()) return false
        val md = MessageDigest.getInstance("SHA-256")
        var total = 0L
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(8192)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                total += count
                if (total > size) return false
                md.update(buffer, 0, count)
            }
        }
        total == size && hex(md.digest()) == expected
    }.getOrDefault(false)

    private fun hash(bytes: ByteArray): String = hex(MessageDigest.getInstance("SHA-256").digest(bytes))
    private fun hex(bytes: ByteArray): String = bytes.joinToString("") { "%02x".format(it) }

    companion object {
        const val MAX_IMAGE_BYTES = 20 * 1024 * 1024
        private val HASH = Regex("[a-f0-9]{64}")
        private val MIME = Regex("image/[A-Za-z0-9!#$&^_.+*-]{1,100}", RegexOption.IGNORE_CASE)
    }
}

internal fun atomicOfflineImageWrite(target: File, bytes: ByteArray) {
    val directory = requireNotNull(target.parentFile)
    check(directory.isDirectory || directory.mkdirs() || directory.isDirectory)
    val temp = File.createTempFile(".pending-", ".tmp", directory)
    try {
        FileOutputStream(temp).use { stream -> stream.write(bytes); stream.fd.sync() }
        try {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    } finally {
        temp.delete()
    }
}


internal fun offlineImageDigest(value: String): String =
    MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
