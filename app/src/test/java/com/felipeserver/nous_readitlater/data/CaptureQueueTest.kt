package com.felipeserver.nous_readitlater.data

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import com.felipeserver.nous_readitlater.processing.ArticleProcessor
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.async
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeout
import java.util.concurrent.atomic.AtomicInteger
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode
import java.io.IOException
import java.util.UUID
import javax.net.ssl.SSLException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
class CaptureQueueTest {
    private val context get() = RuntimeEnvironment.getApplication()
    private fun repository(db: ArticleDatabase, fetcher: HtmlFetcher = object : HtmlFetcher {
        override suspend fun fetch(url: String): FetchedHtml = error("Unexpected network")
    }, processors: List<ArticleProcessor> = emptyList()) = ArticleRepository(
        context, db.articleDao(), processors, fetcher, db,
        syncPreferences = context.getSharedPreferences("queue-test-${UUID.randomUUID()}", Context.MODE_PRIVATE)
    )

    private suspend fun enqueue(db: ArticleDatabase, raw: String): String {
        val id = UUID.randomUUID().toString()
        db.captureQueueDao().insert(CaptureQueueEntry(id, raw, "Fixture",
            SharedInputParser.parse(raw)?.kind == SourceKind.LINK, "queued", 1L, 1L))
        return id
    }

    private suspend fun claim(db: ArticleDatabase, id: String): CaptureLease {
        val token = UUID.randomUUID().toString()
        assertEquals(1, db.captureQueueDao().claim(id, token, 2L))
        return CaptureLease(id, token)
    }

    @Test fun batchValidationRejectsWholeInvalidListAndPreservesDistinctQueries() {
        val batch = parseCaptureLinks("https://example.test/a?q=1\nhttps://example.test/a?q=2 https://example.test/a?q=1")
        assertNull(batch.error)
        assertEquals(listOf("https://example.test/a?q=1", "https://example.test/a?q=2"), batch.urls)
        assertTrue(parseCaptureLinks("https://example.test/a\nnot-a-url").urls.isEmpty())
        assertNotNull(parseCaptureLinks("https://user:pass@example.test/a").error)
        assertNotNull(parseCaptureLinks((1..21).joinToString(" ") { "https://example.test/$it" }).error)
    }

    @Test fun batchIsAtomicAndIdempotentAcrossReopen() = runBlocking {
        val name = "capture-batch-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, ArticleDatabase::class.java, name).build()
        try {
            val urls = parseCaptureLinks("https://example.test/a\nhttps://example.test/b").urls
            val id = UUID.randomUUID().toString()
            val first = persistCaptureLinkBatch(db, urls, id)
            assertEquals(2, first.size)
            assertTrue(first.all { it.requiresNetwork && it.state == "queued" })
            db.close()
            db = Room.databaseBuilder(context, ArticleDatabase::class.java, name).build()
            assertEquals(first.map { it.id }, persistCaptureLinkBatch(db, urls, id).map { it.id })
            assertEquals(2, db.captureQueueDao().recoverable().size)
            assertTrue(runCatching { persistCaptureLinkBatch(db, listOf(urls.first(), "bad"), "invalid") }.isFailure)
            assertEquals(2, db.captureQueueDao().recoverable().size)
            db.captureQueueDao().cancel(first.first().id, 10)
            val repeated = persistCaptureLinkBatch(db, urls, id)
            assertEquals("cancelled", repeated.first().state)
            assertEquals(1, db.captureQueueDao().recoverable().size)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun clearHistoryOnlyRemovesTerminalRowsBeforeCutoff() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val saved = enqueue(db, "Article stays")
            val article = repository(db).captureQueuedContent("Article stays", claim(db, saved))
            val cancelled = enqueue(db, "Cancel")
            val pending = enqueue(db, "Pending")
            val failed = enqueue(db, "Failed")
            val lease = claim(db, failed)
            val dao = db.captureQueueDao()
            dao.cancel(cancelled, 3L)
            dao.fail(failed, lease.token, "failed", "HTTP 404", 3L)
            assertEquals(1, dao.clearHistory(3L))
            assertNull(dao.get(cancelled))
            assertNotNull(dao.get(saved))
            assertEquals(1, dao.clearHistory(Long.MAX_VALUE))
            assertNull(dao.get(saved))
            assertNotNull(db.articleDao().getArticle(article))
            assertNotNull(dao.get(pending))
            assertNotNull(dao.get(failed))
        } finally { db.close() }
    }

    @Test fun migration5To6PreservesArticleAndAnnotation() = runBlocking {
        val name = "capture-migration-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, ArticleDatabase::class.java, name).build()
        try {
            val articleId = repository(db).captureSharedContent("Existing v5 article")
            db.annotationDao().put(ReaderAnnotationEntity(articleId, "note", "Existing", "Preserve", 0, 1L))
            db.openHelper.writableDatabase.apply {
                execSQL("DROP TABLE capture_queue")
                execSQL("PRAGMA user_version = 5")
            }
            db.close()
            db = Room.databaseBuilder(context, ArticleDatabase::class.java, name)
                .addMigrations(ArticleDatabase.MIGRATION_5_6).build()
            assertEquals("Existing v5 article", db.articleDao().getArticle(articleId)?.primaryMarkdown)
            assertEquals("Preserve", db.annotationDao().get(articleId, "note")?.note)
            val id = enqueue(db, "New queue row")
            assertEquals("queued", db.captureQueueDao().get(id)?.state)
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun persistedAcrossReopenAndAtomicTextCompletion() = runBlocking {
        val name = "capture-queue-${UUID.randomUUID()}.db"
        var db = Room.databaseBuilder(context, ArticleDatabase::class.java, name).build()
        try {
            val id = enqueue(db, "Offline note")
            val stale = claim(db, id)
            db.close()
            db = Room.databaseBuilder(context, ArticleDatabase::class.java, name).build()
            assertEquals(id, db.captureQueueDao().recoverable().single().id)
            val newLease = claim(db, id)
            assertTrue(runCatching { repository(db).captureQueuedContent("Offline note", stale) }.exceptionOrNull() is CaptureLeaseLost)
            val repo = repository(db)
            val article = repo.captureQueuedContent("Offline note", newLease)
            val saved = db.captureQueueDao().get(id)!!
            assertEquals("saved", saved.state)
            assertEquals(article, saved.articleId)
            assertNull(saved.rawText)
            assertNull(saved.token)
            assertEquals("Offline note", db.articleDao().getArticle(article)?.primaryMarkdown)
            assertEquals(0, db.captureQueueDao().claim(id, "duplicate", 3L))
            assertEquals(1, db.articleDao().allArticles().size)
            assertTrue(db.captureQueueDao().recoverable().isEmpty())
        } finally { db.close(); context.deleteDatabase(name) }
    }

    @Test fun cancellationDuringFetchCannotCommitArticle() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val raw = "https://example.test/queued"
            val id = enqueue(db, raw)
            val lease = claim(db, id)
            val repo = repository(db, object : HtmlFetcher {
                override suspend fun fetch(url: String): FetchedHtml {
                    assertEquals("downloading", db.captureQueueDao().get(id)?.state)
                    assertEquals(1, db.captureQueueDao().cancel(id, 3L))
                    return FetchedHtml("<article>Body</article>", url)
                }
            })
            assertTrue(runCatching { repo.captureQueuedContent(raw, lease) }.exceptionOrNull() is CaptureLeaseLost)
            assertTrue(db.articleDao().allArticles().isEmpty())
            val cancelled = db.captureQueueDao().get(id)!!
            assertEquals("cancelled", cancelled.state)
            assertNull(cancelled.rawText)
            assertEquals(0, db.captureQueueDao().retry(id, 4L))
        } finally { db.close() }
    }

    @Test fun failedEntryRetainsInputAndManualRetryResetsAttempts() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val id = enqueue(db, "https://example.test/retry")
            val lease = claim(db, id)
            val dao = db.captureQueueDao()
            assertEquals(1, dao.fail(id, lease.token, "failed", "HTTP 404", 3L))
            assertEquals("https://example.test/retry", dao.get(id)?.rawText)
            assertEquals(1, dao.retry(id, 4L))
            assertEquals(0, dao.get(id)?.attempts)
            val fresh = claim(db, id)
            assertEquals(0, dao.complete(id, lease.token, "wrong", 5L))
            assertEquals(1, dao.complete(id, fresh.token, "correct", 5L))
            assertEquals("correct", dao.get(id)?.articleId)
        } finally { db.close() }
    }

    @Test fun duplicateUrlCompletesQueueWithoutAnotherDownload() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        var articleId: String? = null
        try {
            val url = "https://example.test/duplicate"
            var fetches = 0
            val processor = object : ArticleProcessor {
                override val id = ProcessorId.KLEAD
                override val version = "test"
                override suspend fun process(html: String, sourceUrl: String) = ProcessingOutput("Fixture content", "Title")
            }
            val repo = repository(db, object : HtmlFetcher {
                override suspend fun fetch(url: String): FetchedHtml {
                    fetches++
                    return FetchedHtml("<article>Body</article>", url)
                }
            }, listOf(processor))
            val first = enqueue(db, url)
            articleId = repo.captureQueuedContent(url, claim(db, first))
            val second = enqueue(db, url)
            assertEquals(articleId, repo.captureQueuedContent(url, claim(db, second)))
            assertEquals(1, fetches)
            assertEquals(1, db.articleDao().allArticles().size)
            assertEquals(articleId, db.captureQueueDao().get(second)?.articleId)
            assertNull(db.captureQueueDao().get(second)?.rawText)
        } finally {
            articleId?.let { repository(db).delete(it) }
            db.close()
        }
    }

    @Test fun canonicalDuplicateKeepsOriginalUrlAndReadingStateWithoutNetwork() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val original = ArticleEntity("existing", "HTTPS://Example.TEST:443?q=1#view", "Existing", null, null,
                SourceKind.LINK.storedValue, null, "Original body", null, 1L, archivedAt = 5L,
                isRead = true, readProgress = .8f, lastOpenedAt = 6L)
            db.articleDao().upsertArticle(original)
            db.annotationDao().put(ReaderAnnotationEntity(original.id, "note", "quote", "keep", null, 1L))
            val raw = "https://example.test/?q=1#view"
            val id = enqueue(db, raw)
            assertEquals(original.id, repository(db).captureQueuedContent(raw, claim(db, id)))
            assertEquals(original, db.articleDao().getArticle(original.id))
            assertEquals("keep", db.annotationDao().get(original.id, "note")?.note)
            assertEquals(original.id, db.captureQueueDao().get(id)?.articleId)
            assertEquals(1, db.articleDao().allArticles().size)
        } finally { db.close() }
    }

    @Test fun canonicalLookupAfterRedirectPreservesDistinctQueriesAndOrigin(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            fun article(id: String, url: String, time: Long) = ArticleEntity(id, url, id, null, null,
                SourceKind.LINK.storedValue, null, "Body", null, time)
            val original = article("existing", "HTTPS://Example.TEST:443/?q=1#view", 1L)
            db.articleDao().upsertArticle(original)
            db.articleDao().upsertArticle(article("other-query", "https://example.test/?q=2#view", 9L))
            db.articleDao().upsertArticle(article("other-host", "https://example.test.evil/?q=1#view", 10L))
            var fetches = 0
            val repo = repository(db, object : HtmlFetcher {
                override suspend fun fetch(url: String): FetchedHtml {
                    fetches++
                    return FetchedHtml("<article>Body</article>", "https://example.test/?q=1#view")
                }
            })
            val raw = "https://redirect.test/link"
            val id = enqueue(db, raw)
            assertEquals(original.id, repo.captureQueuedContent(raw, claim(db, id)))
            assertEquals(1, fetches)
            assertEquals(3, db.articleDao().allArticles().size)
        } finally { db.close() }
    }

    @Test fun canonicalLookupAcrossLargeLibraryKeepsPaginationAndDeterministicReuse(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val dao = db.articleDao()
            val body = "Stored article content. ".repeat(180)
            fun article(id: String, url: String, time: Long, text: String = body,
                kind: String = SourceKind.LINK.storedValue) = ArticleEntity(
                id, url, id, null, null, kind, null, text, null, time)
            val request = "https://example.test/?q=1#view"
            val spelling = "HTTPS://Example.TEST:443?q=1#view"
            db.withTransaction {
                for (n in 0 until 4096) {
                    val id = "bulk-" + n.toString().padStart(5, '0')
                    val host = when {
                        n < 257 -> "EXAMPLE.TEST"
                        n % 2 == 0 -> "example.test.evil"
                        else -> "other.test"
                    }
                    dao.upsertArticle(article(id, "https://" + host + "/article/" + n, n.toLong()))
                }
                dao.upsertArticle(article("aaa-older", spelling, 10))
                dao.upsertArticle(article("yyy-winner", spelling, 9000))
                dao.upsertArticle(article("zzz-tie", spelling, 9000))
                dao.upsertArticle(article("blank", request, 99999, " "))
                dao.upsertArticle(article("text", request, 99999, kind = SourceKind.TEXT.storedValue))
            }
            var after = ""
            val pages = mutableListOf<CapturedLinkCandidate>()
            while (true) {
                val page = dao.capturedLinkCandidates("https://example.test", after, 128)
                assertTrue(page.size <= 128)
                pages += page
                if (page.size < 128) break
                after = page.last().id
            }
            assertEquals(260, pages.size)
            assertEquals(260, pages.map { it.id }.toSet().size)
            assertTrue(pages.none { it.url.contains(".evil") })
            assertNull(dao.findCapturedLinkId(request))
            val repo = repository(db)
            val timings = (1..3).map {
                val id = enqueue(db, request)
                val lease = claim(db, id)
                val start = System.nanoTime()
                assertEquals("yyy-winner", repo.captureQueuedContent(request, lease))
                val elapsed = (System.nanoTime() - start) / 1_000_000.0
                assertEquals("yyy-winner", db.captureQueueDao().get(id)?.articleId)
                elapsed
            }
            println("Canonical lookup workload: rows=4101 candidates=260 pageSize=128 samplesMs=" + timings +
                " medianMs=" + timings.sorted()[timings.size / 2])
            // Exact matches remain preferred even if a canonical match is newer.
            dao.upsertArticle(article("exact-b", request, 5))
            dao.upsertArticle(article("exact-a", request, 5))
            val exact = enqueue(db, request)
            assertEquals("exact-a", repo.captureQueuedContent(request, claim(db, exact)))
            assertEquals("exact-a", dao.findCapturedLinkId(request))
            assertEquals(body, dao.getArticle("yyy-winner")?.primaryMarkdown)
            assertEquals(spelling, dao.getArticle("yyy-winner")?.url)
            assertEquals(4103, db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM articles").use {
                check(it.moveToFirst()); it.getInt(0)
            })
        } finally { db.close() }
    }

    @Test fun independentRepositoriesRaceCanonicalCaptureAndCommitOneArticleAndOutbox(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val snapshots = File(context.filesDir, "capture-snapshots")
        fun snapshotNames() = snapshots.listFiles().orEmpty().map { it.name }.toSet()
        val before = snapshotNames()
        val prefs = context.getSharedPreferences("race-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        val account = "race-account"
        check(prefs.edit().putString("active_account", account).commit())
        try {
            val entered = AtomicInteger()
            val bothExtracting = CompletableDeferred<Unit>()
            val processor = object : ArticleProcessor {
                override val id = ProcessorId.KLEAD
                override val version = "test"
                override suspend fun process(html: String, sourceUrl: String): ProcessingOutput {
                    if (entered.incrementAndGet() == 2) bothExtracting.complete(Unit)
                    withTimeout(15_000) { bothExtracting.await() }
                    return ProcessingOutput("Readable race body", "Race")
                }
            }
            val fetcher = object : HtmlFetcher {
                override suspend fun fetch(url: String) = FetchedHtml("<article>Race</article>", url)
            }
            fun repo() = ArticleRepository(context, db.articleDao(), listOf(processor), fetcher, db,
                syncPreferences = prefs)
            val rawA = "https://example.test/?q=1"
            val rawB = "HTTPS://Example.TEST:443?q=1"
            val queueA = enqueue(db, rawA)
            val queueB = enqueue(db, rawB)
            val leaseA = claim(db, queueA)
            val leaseB = claim(db, queueB)
            val a = async { repo().captureQueuedContent(rawA, leaseA) }
            val b = async { repo().captureQueuedContent(rawB, leaseB) }
            val ids = withTimeout(20_000) { listOf(a.await(), b.await()) }
            assertEquals(2, entered.get())
            assertEquals(ids.first(), ids.last())
            val article = db.articleDao().allArticles().single()
            assertEquals(ids.first(), article.id)
            assertEquals("Readable race body", article.primaryMarkdown)
            assertEquals(article.id, db.captureQueueDao().get(queueA)?.articleId)
            assertEquals(article.id, db.captureQueueDao().get(queueB)?.articleId)
            assertEquals("saved", db.captureQueueDao().get(queueA)?.state)
            assertEquals("saved", db.captureQueueDao().get(queueB)?.state)
            assertEquals(article.id, db.syncDao().pending(account).single().articleId)
            assertEquals(1L, db.syncDao().clock(account))
            assertNotNull(db.articleDao().getResult(article.id, ProcessorId.KLEAD.storedValue))
            val snapshot = requireNotNull(article.snapshotFile)
            assertEquals(setOf(snapshot), snapshotNames() - before)
            assertTrue(File(snapshots, snapshot).isFile)
        } finally {
            (snapshotNames() - before).forEach { File(snapshots, it).delete() }
            db.close()
        }
    }

    @Test fun interruptedCompletionRollsBackArticleResultsOutboxAndSnapshotThenRetries(): Unit = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val snapshots = File(context.filesDir, "capture-snapshots")
        fun snapshotNames() = snapshots.listFiles().orEmpty().map { it.name }.toSet()
        val before = snapshotNames()
        val prefs = context.getSharedPreferences("rollback-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        val account = "rollback-account"
        check(prefs.edit().putString("active_account", account).commit())
        try {
            val processor = object : ArticleProcessor {
                override val id = ProcessorId.KLEAD
                override val version = "test"
                override suspend fun process(html: String, sourceUrl: String) = ProcessingOutput("Readable body", "Title")
            }
            val fetcher = object : HtmlFetcher {
                override suspend fun fetch(url: String) = FetchedHtml("<article>Body</article>", url)
            }
            val repo = ArticleRepository(context, db.articleDao(), listOf(processor), fetcher, db, syncPreferences = prefs)
            val raw = "https://example.test/interrupted"
            val queue = enqueue(db, raw)
            val lease = claim(db, queue)
            // Inject a failure at the final SQL update, after article,
            // processor result, outbox and snapshot have been staged.
            db.openHelper.writableDatabase.execSQL("""
                CREATE TRIGGER fail_capture_commit BEFORE UPDATE OF state ON capture_queue
                WHEN NEW.state = 'saved' BEGIN
                    SELECT RAISE(ABORT, 'injected capture completion failure');
                END
            """.trimIndent())
            val failure = runCatching { repo.captureQueuedContent(raw, lease) }.exceptionOrNull()
            assertNotNull(failure)
            assertTrue(failure.toString().contains("injected capture completion failure"))
            assertTrue(db.articleDao().allArticles().isEmpty())
            assertTrue(db.syncDao().pending(account).isEmpty())
            assertTrue(db.syncDao().allStates(account).isEmpty())
            assertNull(db.syncDao().clock(account))
            assertEquals(0, db.openHelper.readableDatabase.query("SELECT COUNT(*) FROM processing_results").use {
                check(it.moveToFirst()); it.getInt(0)
            })
            assertEquals(before, snapshotNames())
            assertEquals(raw, db.captureQueueDao().get(queue)?.rawText)
            assertEquals("saving", db.captureQueueDao().get(queue)?.state)
            db.openHelper.writableDatabase.execSQL("DROP TRIGGER fail_capture_commit")
            val fresh = claim(db, queue)
            val id = repo.captureQueuedContent(raw, fresh)
            val article = requireNotNull(db.articleDao().getArticle(id))
            assertEquals("saved", db.captureQueueDao().get(queue)?.state)
            assertEquals(id, db.syncDao().pending(account).single().articleId)
            assertEquals(1L, db.syncDao().clock(account))
            assertNotNull(db.articleDao().getResult(id, ProcessorId.KLEAD.storedValue))
            assertEquals(setOf(requireNotNull(article.snapshotFile)), snapshotNames() - before)
        } finally {
            (snapshotNames() - before).forEach { File(snapshots, it).delete() }
            db.close()
        }
    }

    @Test fun retryPolicyIsBoundedAndRespectsPermanentErrors() {
        assertTrue(captureQueueCanRetry(IOException(), 1))
        assertFalse(captureQueueCanRetry(IOException(), 3))
        assertFalse(captureQueueCanRetry(SSLException("invalid"), 1))
        assertFalse(captureQueueCanRetry(CaptureHttpException(404), 1))
        assertTrue(captureQueueCanRetry(CaptureHttpException(503, "30"), 1))
        assertFalse(captureQueueCanRetry(CaptureHttpException(429, "120"), 1))
        assertFalse(captureQueueCanRetry(CaptureHttpException(429, "Wed, 16 Dec 2026 00:00:00 GMT"), 1))
    }
}
