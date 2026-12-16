package com.felipeserver.nous_readitlater.sync

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineImageAttemptsTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun missingMarkerRepairsInterruptedAttemptAndTerminalMarkerSurvivesReopen() {
        val root = temp.newFolder()
        val store = OfflineImageAttempts(root)
        val revision = store.revision("https://example.com/a", "![a](a.png)")
        assertFalse(store.attempted("a", revision))
        store.record("a", revision)
        assertTrue(OfflineImageAttempts(root).attempted("a", revision))
        assertFalse(store.attempted("b", revision))
    }

    @Test fun revisedContentOrBaseUrlMakesPreviousAttemptStale() {
        val store = OfflineImageAttempts(temp.newFolder())
        val revision = store.revision("https://example.com/a", "![a](a.png)")
        store.record("a", revision)
        assertFalse(store.attempted("a", store.revision("https://example.com/b", "![a](a.png)")))
        val revised = store.revision("https://example.com/a", "![b](b.png)")
        assertFalse(store.attempted("a", revised))
        store.record("a", revised)
        assertFalse(store.attempted("a", revision))
        assertTrue(store.attempted("a", revised))
    }

    @Test fun corruptMarkerIsNotTerminalAndPathIsHashed() {
        val root = temp.newFolder()
        val store = OfflineImageAttempts(root)
        val revision = store.revision("https://example.com/a", "![a](a.png)")
        store.record("../outside", revision)
        val marker = root.listFiles()!!.single()
        assertTrue(marker.canonicalPath.startsWith(root.canonicalPath + java.io.File.separator))
        marker.writeText("invalid")
        assertFalse(store.attempted("../outside", revision))
    }
}
