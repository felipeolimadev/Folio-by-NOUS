package com.felipeserver.nous_readitlater.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueReadingSelectionTest {
    @Test
    fun lastOpenedUnfinishedArticleWinsEvenAtZeroProgress() {
        val opened = article("last-opened", 10).copy(lastOpenedAt = 40)
        val previous = article("previous", 20).copy(lastOpenedAt = 30, readProgress = 0.7f)
        val newestSaved = article("newest-saved", 50)

        assertEquals(opened, selectContinueReadingArticle(listOf(newestSaved, previous, opened)))
    }

    @Test
    fun excludesCompletedAndArchivedAndFallsBackToNewestSaved() {
        val archived = article("archived", 12).copy(lastOpenedAt = 45, archivedAt = 50)
        val markedRead = article("read", 15).copy(lastOpenedAt = 40, isRead = true)
        val atEnd = article("finished", 20).copy(lastOpenedAt = 30, readProgress = 1f)
        val older = article("older", 5)
        val newest = article("newest", 10)

        assertEquals(newest, selectContinueReadingArticle(listOf(archived, markedRead, atEnd, older, newest)))
        assertNull(selectContinueReadingArticle(listOf(archived, markedRead, atEnd)))
    }

    private fun article(id: String, savedAt: Long) = SavedArticle(
        id = id,
        url = null,
        title = id,
        author = null,
        excerpt = null,
        sourceKind = SourceKind.TEXT,
        snapshotFile = null,
        primaryMarkdown = "Artigo",
        primaryProcessor = null,
        createdAt = savedAt,
        error = null,
    )
}
