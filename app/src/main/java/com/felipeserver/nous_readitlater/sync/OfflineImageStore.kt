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

    /** Restoring a backup must not fail simply because the automatic download
     * allowance has been reached. Both paths share the same write lock. */
    fun put(articleId: String, reference: String, mimeType: String, bytes: ByteArray) {
        synchronized(WRITE_LOCK) {
            if (!write(articleId, reference, mimeType, bytes, null)) throw java.io.IOException("Unable to preserve old image reference")
        }
    }

    fun putAcquired(
        articleId: String, reference: String, mimeType: String, bytes: ByteArray,
        maxBytes: Long = AUTO_DOWNLOAD_LIMIT,
    ): Boolean = putAcquiredIfMissing(articleId, reference, mimeType, bytes, maxBytes) != null

    /** Recheck under the same lock used by Drive restoration. A fetch that
     * completed after a restore must not overwrite that valid image. Returns
     * the actual persisted size, or null when new growth is not allowed. */
    fun putAcquiredIfMissing(
        articleId: String, reference: String, mimeType: String, bytes: ByteArray,
        maxBytes: Long = AUTO_DOWNLOAD_LIMIT,
        onNewMapping: () -> Unit = {},
    ): Long? = synchronized(WRITE_LOCK) {
        require(maxBytes >= 0)
        require(articleId.isNotBlank() && reference.isNotBlank())
        require(MIME.matches(mimeType) && bytes.size in 1..MAX_IMAGE_BYTES)
        val existing = resolve(articleId, reference)
        if (existing != null) return@synchronized existing.size
        if (write(articleId, reference, mimeType, bytes, maxBytes)) {
            onNewMapping()
            bytes.size.toLong()
        } else null
    }

    /** Only current, already published or received mappings may take
     * part in deterministic conflict resolution. Unknown local images are
     * never overwritten; the caller supplies proof under the shared lock.
     * The lowest (hash, MIME) wins independently of delivery order. */
    fun restoreLateIfMissing(
        articleId: String, reference: String, mime: String, bytes: ByteArray,
        canCompare: (Image) -> Boolean = { false },
        onAccepted: () -> Unit = {},
    ): LateMediaRestore = synchronized(WRITE_LOCK) {
        require(articleId.isNotBlank() && reference.isNotBlank())
        require(MIME.matches(mime) && bytes.size in 1..MAX_IMAGE_BYTES)
        val digest = hash(bytes)
        val existing = resolve(articleId, reference)
        if (existing != null) {
            if (existing.file.name == digest && existing.mimeType == mime) {
                onAccepted()
                return@synchronized LateMediaRestore.ALREADY_PRESENT
            }
            if (!canCompare(existing)) return@synchronized LateMediaRestore.LOCAL_CONFLICT
            if (existing.file.name < digest ||
                (existing.file.name == digest && existing.mimeType < mime)) {
                return@synchronized LateMediaRestore.PREFERRED_LOCAL
            }
        }
        if (!write(articleId, reference, mime, bytes, null)) throw java.io.IOException("Unable to restore late image")
        // If the witness write fails after mapping publication, leave the
        // inbox pending; replay of identical bytes will repair the witness.
        onAccepted()
        LateMediaRestore.STORED
    }

    private fun write(articleId: String, reference: String, mimeType: String,
                      bytes: ByteArray, maxBytes: Long?): Boolean {
        require(articleId.isNotBlank() && reference.isNotBlank())
        require(MIME.matches(mimeType) && bytes.size in 1..MAX_IMAGE_BYTES)
        val digest = hash(bytes)
        val blob = File(blobs, digest)
        if (!valid(blob, digest, bytes.size.toLong())) {
            val growth = bytes.size.toLong() - blob.takeIf { it.isFile }?.length().let { it ?: 0L }
            if (maxBytes != null && growth > 0) {
                val used = blobBytes() ?: return false
                if (used > maxBytes || growth > maxBytes - used) return false
            }
            atomicOfflineImageWrite(blob, bytes)
        }
        val record = listOf("1", digest, bytes.size.toString(), mimeType).joinToString("\n")
        val index = mapping(articleId, reference)
        if (index.isFile && index.length() in 1L..512L) {
            val previous = runCatching { index.readLines(Charsets.UTF_8).getOrNull(1) }.getOrNull()
            if (previous != null && previous != digest && HASH.matches(previous)) {
                val old = File(blobs, previous)
                if (old.isFile && !old.setLastModified(System.currentTimeMillis())) {
                    // A failed touch must not expose an in-use previous URI
                    // to immediate collection. Leave the existing reference.
                    return false
                }
            }
        }
        atomicOfflineImageWrite(index, record.toByteArray(Charsets.UTF_8))
        OfflineMediaChanges.published(articleId)
        return true
    }

    /** Counts actual unique blob bytes, not references; null means that the
     * directory could not be safely enumerated. Never assume it is empty. */
    fun blobBytes(): Long? = synchronized(WRITE_LOCK) {
        if (!blobs.exists()) return@synchronized 0L
        val files = blobs.listFiles() ?: return@synchronized null
        files.filter { it.isFile }.sumOf { it.length() }
    }

    fun hasArticleReferences(articleId: String): Boolean =
        File(refs, offlineImageDigest(articleId)).isDirectory

    /** Caller must hold a current ownership snapshot while pruning. Never
     * delete a blob here: renew its grace period before unlinking a mapping.
     * Validate the entire index first so ambiguity cannot cause partial loss. */
    fun pruneArticleReferences(
        articleId: String, retained: Set<String>,
        now: Long = System.currentTimeMillis(), graceMs: Long = ORPHAN_GRACE_MS,
    ): Int = synchronized(WRITE_LOCK) {
        require(graceMs >= 0)
        val directory = File(refs, offlineImageDigest(articleId))
        if (Files.isSymbolicLink(refs.toPath()) || Files.isSymbolicLink(directory.toPath()) ||
            Files.isSymbolicLink(blobs.toPath())) return@synchronized 0
        val files = directory.listFiles() ?: return@synchronized 0
        val keys = retained.mapTo(hashSetOf(), ::offlineImageDigest)
        val removable = mutableListOf<Pair<File, File>>()
        for (index in files) {
            if (!index.isFile || Files.isSymbolicLink(index.toPath()) ||
                !HASH.matches(index.name) || index.length() !in 1L..512L) return@synchronized 0
            val fields = runCatching { index.readLines(Charsets.UTF_8) }.getOrNull()
                ?: return@synchronized 0
            if (fields.size != 4 || fields[0] != "1" || !HASH.matches(fields[1]) ||
                fields[2].toLongOrNull()?.let { it in 1L..MAX_IMAGE_BYTES.toLong() } != true ||
                !MIME.matches(fields[3])) return@synchronized 0
            val modified = index.lastModified()
            if (index.name in keys || modified <= 0 || modified > now || now - modified < graceMs) continue
            val blob = File(blobs, fields[1])
            if (Files.isSymbolicLink(blob.toPath())) return@synchronized 0
            removable += index to blob
        }
        var removed = 0
        for ((index, blob) in removable) {
            if (blob.exists() && (!blob.isFile || !blob.setLastModified(now))) continue
            if (index.delete()) removed++
        }
        if (removed > 0) OfflineMediaChanges.published(articleId)
        removed
    }

    /** A killed process may leave a private atomic-write staging file.
     * Only reclaim our exact staging-name pattern after the grace period,
     * under the same lock as every blob/index writer. Unknown files and
     * current staging files are never removed by this maintenance pass.
     * Attempt markers use a separate directory and are not touched here. */
    fun collectInterruptedWrites(
        now: Long = System.currentTimeMillis(), graceMs: Long = ORPHAN_GRACE_MS,
    ): Long = synchronized(WRITE_LOCK) {
        require(graceMs >= 0)
        var released = 0L
        fun clean(directory: File) {
            if (Files.isSymbolicLink(directory.toPath())) return
            for (file in directory.listFiles().orEmpty()) {
                if (!file.isFile || Files.isSymbolicLink(file.toPath()) || !STAGING.matches(file.name)) continue
                val modified = file.lastModified()
                if (modified <= 0 || modified > now || now - modified < graceMs) continue
                val size = file.length()
                if (file.delete()) released += size
            }
        }
        clean(blobs)
        for (article in if (Files.isSymbolicLink(refs.toPath())) emptyArray<File>() else refs.listFiles().orEmpty()) {
            if (article.isDirectory && !Files.isSymbolicLink(article.toPath()) && HASH.matches(article.name)) {
                clean(article)
            }
        }
        released
    }

    /** Reclaim only old, provably unreferenced blobs. Fail closed if any
     * reference is unreadable or malformed. Never remove index records here.
     * The grace period also protects readers still using a previous URI. */
    fun collectOrphanedBlobs(
        now: Long = System.currentTimeMillis(), graceMs: Long = ORPHAN_GRACE_MS,
    ): Long = synchronized(WRITE_LOCK) {
        require(graceMs >= 0)
        val referenced = hashSetOf<String>()
        if (refs.exists()) {
            val articles = refs.listFiles() ?: return@synchronized 0L
            for (article in articles) {
                if (!article.isDirectory || !HASH.matches(article.name)) return@synchronized 0L
                val indexes = article.listFiles() ?: return@synchronized 0L
                for (index in indexes) {
                    // Interrupted atomic-write temp files are intentionally
                    // ignored only by aborting this GC pass, not deleting them.
                    if (!index.isFile || !HASH.matches(index.name) ||
                        index.length() !in 1L..512L) return@synchronized 0L
                    val fields = runCatching { index.readLines(Charsets.UTF_8) }.getOrNull()
                        ?: return@synchronized 0L
                    if (fields.size != 4 || fields[0] != "1" ||
                        !HASH.matches(fields[1]) ||
                        fields[2].toLongOrNull()?.let { it in 1L..MAX_IMAGE_BYTES.toLong() } != true ||
                        !MIME.matches(fields[3])) return@synchronized 0L
                    referenced.add(fields[1])
                }
            }
        }
        val files = blobs.listFiles() ?: return@synchronized 0L
        var released = 0L
        for (file in files) {
            if (!file.isFile || !HASH.matches(file.name) || file.name in referenced) continue
            val modified = file.lastModified()
            if (modified <= 0 || modified > now || now - modified < graceMs) continue
            val size = file.length()
            if (file.delete()) released += size
        }
        released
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
        const val AUTO_DOWNLOAD_LIMIT = 512L * 1024 * 1024
        private const val ORPHAN_GRACE_MS = 24L * 60 * 60 * 1000
        // All stores in the application process coordinate blob+index writes
        // and GC. No separate Android process is configured for this store.
        private val WRITE_LOCK = Any()
        private val HASH = Regex("[a-f0-9]{64}")
        private val STAGING = Regex("[.]pending-[0-9]+[.]tmp")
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
