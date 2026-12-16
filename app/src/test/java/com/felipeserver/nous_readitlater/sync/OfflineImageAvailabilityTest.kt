package com.felipeserver.nous_readitlater.sync

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineImageAvailabilityTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun terminalAttemptDoesNotHideMissingOrCorruptedImages() {
        val store = OfflineImageStore(temp.newFolder())
        val markdown = "![a](a.png) ![b](b.png) ![duplicate](a.png)"
        val url = "https://example.com/article"
        val bytes = byteArrayOf(1, 2, 3)
        store.put("a", "a.png", "image/png", bytes)
        fun inspect() = assessOfflineImages(markdown, url, true) { store.resolve("a", it) != null }
        assertEquals(OfflineImageAvailability(2, 1, 1, true), inspect())
        assertFalse(inspect().allPersisted)
        store.put("a", "b.png", "image/png", byteArrayOf(4, 5, 6))
        assertTrue(inspect().allPersisted)
        store.resolve("a", "a.png")!!.file.writeBytes(byteArrayOf(9, 9, 9))
        assertEquals(OfflineImageAvailability(2, 1, 1, true), inspect())
        assertFalse(inspect().allPersisted)
    }

    @Test fun unsupportedAndOverLimitReferencesCannotBeAdvertisedAsRetryable() {
        val markdown = (1..33).joinToString(" ") { "![image](image-" + it + ".png)" } +
            " ![local](file:///unavailable.png)"
        val status = assessOfflineImages(markdown, "https://example.com/article", false) {
            it != "file:///unavailable.png" && it != "image-33.png"
        }
        assertEquals(34, status.total)
        assertEquals(32, status.persisted)
        assertEquals(0, status.retryableMissing)
        assertFalse(status.allPersisted)
    }

    @Test fun unknownIsNotCompleteAndTextOnlyHasNoMarkdownImages() {
        val unknown = assessOfflineImages("![image][undefined]", "https://example.com/a", true) { true }
        assertNull(unknown.total)
        assertFalse(unknown.allPersisted)
        assertEquals(0, unknown.retryableMissing)
        val text = assessOfflineImages("Text and code: `![example](a.png)`", null, false) { false }
        assertEquals(0, text.total)
        assertTrue(text.allPersisted)
        assertEquals(0, text.retryableMissing)
    }

    @Test fun fullAcquisitionBudgetHasRepeatableIntegrityInspectionAndStorageAccounting() {
        val root = temp.newFolder()
        val store = OfflineImageStore(root)
        val url = "https://example.com/article"
        val refs = (1..32).map { "image-" + it + ".png" }
        val markdown = refs.joinToString("\n\n") { "![Image](" + it + ")" }
        val imageBytes = 1024 * 1024
        val budget = 32L * imageBytes
        // Synthetic storage payloads, not image decoder or network fixtures.
        // Each blob differs; the duplicate article must share the same bytes.
        for ((index, ref) in refs.withIndex()) {
            val bytes = ByteArray(imageBytes) { (index + it).toByte() }
            assertTrue(store.putAcquired("first", ref, "image/png", bytes, maxBytes = budget))
            assertTrue(store.putAcquired("second", ref, "image/png", bytes, maxBytes = budget))
        }
        assertEquals(budget, store.blobBytes()!!)
        assertEquals(32, java.io.File(root, "blobs").listFiles()!!.size)
        assertFalse(store.putAcquired("first", "overflow.png", "image/png", byteArrayOf(42), maxBytes = budget))
        val reopened = OfflineImageStore(root)
        fun inspect(article: String): OfflineImageAvailability {
            var checked = 0
            val status = assessOfflineImages(markdown, url, true) {
                checked++
                reopened.resolve(article, it) != null
            }
            assertEquals(32, checked)
            return status
        }
        // Warm the parser, file cache and digest implementation before
        // recording repeatable workload samples. Timings are diagnostics,
        // not a flaky absolute speed assertion or a physical-device claim.
        val expected = OfflineImageAvailability(32, 32, 0, true)
        assertEquals(expected, inspect("first"))
        val samples = (1..5).map {
            val start = System.nanoTime()
            assertEquals(expected, inspect("first"))
            (System.nanoTime() - start) / 1_000_000.0
        }
        assertEquals(expected, inspect("second"))
        println("Offline integrity workload: references=32 bytes=33554432 samplesMs=" + samples +
            " medianMs=" + samples.sorted()[samples.size / 2])
        val target = requireNotNull(reopened.resolve("first", refs.last())).file
        target.writeBytes(ByteArray(imageBytes) { 0 })
        val partial = OfflineImageAvailability(32, 31, 1, true)
        assertEquals(partial, inspect("first"))
        assertEquals(partial, inspect("second"))
        assertEquals(budget, reopened.blobBytes()!!)
    }

}
