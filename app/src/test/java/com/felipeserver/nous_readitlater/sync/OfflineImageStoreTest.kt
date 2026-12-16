package com.felipeserver.nous_readitlater.sync

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class OfflineImageStoreTest {
    @get:Rule val temp = TemporaryFolder()
    private val ref = "https://example.com/image.png"
    private val bytes = byteArrayOf(1, 2, 3, 4, 5)

    @Test fun persistedReferencesSurviveReopeningAndDeduplicateAcrossArticles() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("article-a", ref, "image/png", bytes)
        store.put("article-b", "https://example.com/another.png", "image/png", bytes)
        val reopened = OfflineImageStore(root)
        val a = requireNotNull(reopened.resolve("article-a", ref))
        val b = requireNotNull(reopened.resolve("article-b", "https://example.com/another.png"))
        assertEquals(a.file, b.file)
        assertArrayEquals(bytes, a.file.readBytes())
        assertEquals("image/png", a.mimeType)
        assertEquals(bytes.size.toLong(), a.size)
        assertEquals(1, File(root, "blobs").listFiles()!!.size)
        assertNull(reopened.resolve("article-b", ref))
    }

    @Test fun sameLengthCorruptionIsRejectedAndRepairRestoresSharedBlob() {
        val store = OfflineImageStore(temp.newFolder())
        store.put("a", ref, "image/png", bytes)
        store.put("b", ref, "image/png", bytes)
        val blob = requireNotNull(store.resolve("a", ref)).file
        blob.writeBytes(byteArrayOf(5, 4, 3, 2, 1))
        assertTrue(store.hasReference("a", ref))
        assertNull(store.resolve("a", ref))
        assertNull(store.resolve("b", ref))
        store.put("a", ref, "image/png", bytes)
        assertArrayEquals(bytes, requireNotNull(store.resolve("b", ref)).file.readBytes())
    }

    @Test fun updatingReferenceDoesNotInvalidateOtherArticle() {
        val store = OfflineImageStore(temp.newFolder())
        store.put("a", ref, "image/png", bytes)
        store.put("b", ref, "image/png", bytes)
        val changed = byteArrayOf(9, 8, 7)
        store.put("a", ref, "image/webp", changed)
        assertArrayEquals(changed, requireNotNull(store.resolve("a", ref)).file.readBytes())
        assertArrayEquals(bytes, requireNotNull(store.resolve("b", ref)).file.readBytes())
        assertEquals("image/webp", store.resolve("a", ref)?.mimeType)
    }

    @Test fun missingBlobAndMalformedMappingAreNotOfflineReady() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        requireNotNull(store.resolve("a", ref)).file.delete()
        assertNull(store.resolve("a", ref))
        store.put("a", ref, "image/png", bytes)
        val record = File(root, "refs").walkTopDown().first { it.isFile }
        record.writeText("1\n../../outside\n5\nimage/png")
        assertNull(store.resolve("a", ref))
    }

    @Test fun automaticLimitCountsUniqueBytesAndNeverEvictsExistingImages() {
        val root = temp.newFolder()
        val a = OfflineImageStore(root)
        val b = OfflineImageStore(root)
        assertTrue(a.putAcquired("a", ref, "image/png", bytes, maxBytes = 5))
        assertTrue(b.putAcquired("b", ref, "image/png", bytes, maxBytes = 5))
        assertEquals(5L, a.blobBytes()!!)
        assertFalse(b.putAcquired("c", ref, "image/png", byteArrayOf(6), maxBytes = 5))
        assertFalse(b.hasReference("c", ref))
        assertArrayEquals(bytes, a.resolve("a", ref)!!.file.readBytes())
        // Restore is not silently truncated by the automatic quota.
        b.put("restored", ref, "image/png", byteArrayOf(6))
        assertEquals(6L, a.blobBytes()!!)
        assertTrue(a.putAcquired("d", ref, "image/png", bytes, maxBytes = 5))
    }

    @Test fun collectionPreservesSharedAndRecentlyOrphanedBlobs() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        store.put("b", ref, "image/png", bytes)
        val shared = store.resolve("a", ref)!!.file
        store.put("a", ref, "image/png", byteArrayOf(6))
        val previous = store.resolve("a", ref)!!.file
        store.put("a", ref, "image/png", byteArrayOf(7))
        val now = System.currentTimeMillis() + 1000
        val grace = 60_000L
        assertTrue(shared.setLastModified(now - 2 * grace))
        assertEquals(0L, store.collectOrphanedBlobs(now, grace))
        assertTrue(previous.exists())
        assertTrue(previous.setLastModified(now - 2 * grace))
        assertEquals(1L, store.collectOrphanedBlobs(now, grace))
        assertFalse(previous.exists())
        assertArrayEquals(bytes, store.resolve("b", ref)!!.file.readBytes())
        assertArrayEquals(byteArrayOf(7), store.resolve("a", ref)!!.file.readBytes())
    }

    @Test fun malformedIndexPreventsCollectionRatherThanGuessingOwnership() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        val old = store.resolve("a", ref)!!.file
        store.put("a", ref, "image/png", byteArrayOf(6))
        val record = File(root, "refs").walkTopDown().first { it.isFile }
        record.writeText("invalid")
        assertTrue(old.setLastModified(1L))
        assertEquals(0L, store.collectOrphanedBlobs())
        assertTrue(old.exists())
    }

    @Test fun automaticFetchPreservesValidConcurrentRestoreAndReturnsItsSize() {
        val root = temp.newFolder()
        val acquisition = OfflineImageStore(root)
        val restoration = OfflineImageStore(root)
        val restored = byteArrayOf(9, 8, 7)
        assertNull(acquisition.resolve("a", ref))
        restoration.put("a", ref, "image/png", restored)
        assertEquals(3L, acquisition.putAcquiredIfMissing("a", ref, "image/png", bytes)!!)
        assertArrayEquals(restored, acquisition.resolve("a", ref)!!.file.readBytes())
        assertEquals(3L, acquisition.blobBytes()!!)
    }

    @Test fun automaticFetchRepairsCorruptReferenceWithoutOverwritingValidCopies() {
        val store = OfflineImageStore(temp.newFolder())
        store.put("a", ref, "image/png", bytes)
        store.resolve("a", ref)!!.file.writeBytes(byteArrayOf(9, 9, 9, 9, 9))
        assertNull(store.resolve("a", ref))
        assertEquals(5L, store.putAcquiredIfMissing("a", ref, "image/png", bytes)!!)
        assertArrayEquals(bytes, store.resolve("a", ref)!!.file.readBytes())
    }

    @Test fun interruptedWritesAreReclaimedWithoutRemovingCurrentOrUnknownFiles() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        val blob = store.resolve("a", ref)!!.file
        val index = File(root, "refs").walkTopDown().first { it.isFile }
        val grace = 60_000L
        val now = System.currentTimeMillis() + 1000
        val oldBlob = File.createTempFile(".pending-", ".tmp", blob.parentFile).apply {
            writeBytes(byteArrayOf(1, 2)); assertTrue(setLastModified(now - 2 * grace))
        }
        val oldIndex = File.createTempFile(".pending-", ".tmp", index.parentFile).apply {
            writeBytes(byteArrayOf(3)); assertTrue(setLastModified(now - 2 * grace))
        }
        val fresh = File.createTempFile(".pending-", ".tmp", index.parentFile).apply { writeText("fresh") }
        val unknown = File(blob.parentFile, "unrecognized.tmp").apply {
            writeText("keep"); assertTrue(setLastModified(now - 2 * grace))
        }
        assertEquals(3L, store.collectInterruptedWrites(now, grace))
        assertFalse(oldBlob.exists())
        assertFalse(oldIndex.exists())
        assertTrue(fresh.exists())
        assertTrue(unknown.exists())
        assertArrayEquals(bytes, store.resolve("a", ref)!!.file.readBytes())
        assertEquals(0L, store.collectInterruptedWrites(now, grace))
    }

    @Test fun staleIndexStagingNoLongerPermanentlyBlocksOrphanCollection() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        val old = store.resolve("a", ref)!!.file
        store.put("a", ref, "image/png", byteArrayOf(6))
        val index = File(root, "refs").walkTopDown().first { it.isFile }
        val staging = File.createTempFile(".pending-", ".tmp", index.parentFile)
        val now = System.currentTimeMillis() + 1000
        val grace = 60_000L
        assertTrue(old.setLastModified(now - 2 * grace))
        assertTrue(staging.setLastModified(now - 2 * grace))
        assertEquals(0L, store.collectOrphanedBlobs(now, grace))
        assertTrue(old.exists())
        store.collectInterruptedWrites(now, grace)
        assertFalse(staging.exists())
        assertEquals(5L, store.collectOrphanedBlobs(now, grace))
        assertArrayEquals(byteArrayOf(6), store.resolve("a", ref)!!.file.readBytes())
    }

    @Test fun pruningObsoleteIndexPreservesSharedBlobAndRenewsGrace() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        store.put("b", ref, "image/png", bytes)
        val shared = store.resolve("a", ref)!!.file
        store.put("a", "keep", "image/png", byteArrayOf(7))
        val now = System.currentTimeMillis() + 1000
        val grace = 60_000L
        File(root, "refs").walkTopDown().filter { it.isFile }.forEach {
            assertTrue(it.setLastModified(now - 2 * grace))
        }
        assertEquals(1, store.pruneArticleReferences("a", setOf("keep"), now, grace))
        assertNull(store.resolve("a", ref))
        assertArrayEquals(bytes, store.resolve("b", ref)!!.file.readBytes())
        assertArrayEquals(byteArrayOf(7), store.resolve("a", "keep")!!.file.readBytes())
        assertEquals(now, shared.lastModified())
        assertEquals(0L, store.collectOrphanedBlobs(now, grace))
    }

    @Test fun auditPreservesFreshAndMalformedIndexes() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        store.put("a", ref, "image/png", bytes)
        store.put("a", "other", "image/png", byteArrayOf(6))
        val now = System.currentTimeMillis() + 1000
        val grace = 60_000L
        assertEquals(0, store.pruneArticleReferences("a", emptySet(), now, grace))
        val records = File(root, "refs").walkTopDown().filter { it.isFile }.toList()
        records.forEach { assertTrue(it.setLastModified(now - 2 * grace)) }
        records.first().writeText("invalid")
        assertEquals(0, store.pruneArticleReferences("a", emptySet(), now, grace))
        assertTrue(records.all { it.exists() })
    }

    @Test fun invalidInputsDoNotPublishReferences() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        assertThrows(IllegalArgumentException::class.java) { store.put("a", ref, "text/html", bytes) }
        assertThrows(IllegalArgumentException::class.java) { store.put("a", ref, "image/png", byteArrayOf()) }
        assertThrows(IllegalArgumentException::class.java) {
            store.put("a", ref, "image/png", ByteArray(OfflineImageStore.MAX_IMAGE_BYTES + 1))
        }
        assertFalse(store.hasReference("a", ref))
        store.put("../article", "../ref", "image/png", bytes)
        assertTrue(requireNotNull(store.resolve("../article", "../ref")).file.canonicalPath.startsWith(root.canonicalPath + File.separator))
    }
}
