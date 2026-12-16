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
}
