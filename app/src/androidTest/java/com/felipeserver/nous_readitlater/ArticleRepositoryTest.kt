package com.felipeserver.nous_readitlater

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.FetchedHtml
import com.felipeserver.nous_readitlater.data.HtmlFetcher
import com.felipeserver.nous_readitlater.data.ProcessingOutput
import com.felipeserver.nous_readitlater.data.ProcessorId
import com.felipeserver.nous_readitlater.processing.ArticleProcessor
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ArticleRepositoryTest {
    @Test
    fun sharedTextIsStoredAsMarkdownWithoutFetchingOrRunningProcessors() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val receivedHtml = mutableListOf<String>()
        val repository = ArticleRepository(
            context = context,
            dao = database.articleDao(),
            processors = listOf(RecordingProcessor(ProcessorId.KLEAD, receivedHtml)),
            fetcher = object : HtmlFetcher {
                override suspend fun fetch(url: String): FetchedHtml = error("plain text must not be fetched")
            },
        )

        var articleId: String? = null
        try {
            articleId = repository.captureSharedContent("## Anotações\n\nTexto para ler depois.")
            val article = database.articleDao().getArticle(articleId)

            assertEquals("## Anotações\n\nTexto para ler depois.", article?.primaryMarkdown)
            assertEquals("text", article?.sourceKind)
            assertEquals(null, article?.snapshotFile)
            assertTrue(receivedHtml.isEmpty())
        } finally {
            articleId?.let { repository.delete(it) }
            database.close()
        }
    }

    @Test
    fun bothResultsCanBeStoredSelectedAndReprocessedFromTheLocalSnapshot() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val receivedHtml = mutableListOf<String>()
        val processors = listOf(
            RecordingProcessor(ProcessorId.KLEAD, receivedHtml),
            RecordingProcessor(ProcessorId.READABILITY_XBERG, receivedHtml),
        )
        val repository = ArticleRepository(
            context = context,
            dao = database.articleDao(),
            processors = processors,
            fetcher = object : HtmlFetcher {
                override suspend fun fetch(url: String) = FetchedHtml(
                    "<html><body><article><h1>Offline</h1><p>Snapshot body</p></article></body></html>",
                    url,
                )
            },
        )

        var articleId: String? = null
        try {
            val savedId = repository.captureSharedContent("https://example.com/article")
            articleId = savedId
            val savedArticle = database.articleDao().getArticle(savedId)
            val klead = database.articleDao().getResult(savedId, ProcessorId.KLEAD.storedValue)
            val second = database.articleDao().getResult(savedId, ProcessorId.READABILITY_XBERG.storedValue)
            assertNotNull(savedArticle?.snapshotFile)
            assertNotNull(klead?.markdown)
            assertNotNull(second?.markdown)
            assertEquals("https://example.com/article", savedArticle?.url)

            repository.selectPrimary(savedId, ProcessorId.READABILITY_XBERG.storedValue)
            repository.reprocess(savedId, ProcessorId.KLEAD)

            assertEquals(3, receivedHtml.size)
            assertTrue(receivedHtml.all { it.contains("Snapshot body") })
            assertEquals("# ${ProcessorId.READABILITY_XBERG.displayName}\n\nSnapshot body", database.articleDao().getArticle(savedId)?.primaryMarkdown)
            assertEquals(ProcessorId.READABILITY_XBERG.storedValue, database.articleDao().getArticle(savedId)?.primaryProcessor)
        } finally {
            articleId?.let { repository.delete(it) }
            database.close()
        }
    }

    @Test
    fun failedReprocessingPreservesThePreviousVariantAndPrimaryContent() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val processor = RecordingProcessor(ProcessorId.KLEAD, mutableListOf())
        val repository = ArticleRepository(
            context = context,
            dao = database.articleDao(),
            processors = listOf(processor),
            fetcher = object : HtmlFetcher {
                override suspend fun fetch(url: String) = FetchedHtml("<article>Saved snapshot</article>", url)
            },
        )

        var articleId: String? = null
        try {
            articleId = repository.captureSharedContent("https://example.com/article")
            val primaryBefore = database.articleDao().getArticle(articleId)?.primaryMarkdown
            val resultBefore = database.articleDao().getResult(articleId, ProcessorId.KLEAD.storedValue)?.markdown
            processor.shouldFail = true

            val failure = runCatching { repository.reprocess(articleId, ProcessorId.KLEAD) }
            val resultAfter = database.articleDao().getResult(articleId, ProcessorId.KLEAD.storedValue)

            assertTrue(failure.isFailure)
            assertEquals(resultBefore, resultAfter?.markdown)
            assertNotNull(resultAfter?.lastError)
            assertEquals(primaryBefore, database.articleDao().getArticle(articleId)?.primaryMarkdown)
        } finally {
            articleId?.let { repository.delete(it) }
            database.close()
        }
    }

    private class RecordingProcessor(
        override val id: ProcessorId,
        private val receivedHtml: MutableList<String>,
    ) : ArticleProcessor {
        override val version = "test-1"
        var shouldFail = false

        override suspend fun process(html: String, sourceUrl: String): ProcessingOutput {
            receivedHtml += html
            if (shouldFail) throw IllegalStateException("expected failure")
            return ProcessingOutput(markdown = "# ${id.displayName}\n\nSnapshot body")
        }
    }
}
