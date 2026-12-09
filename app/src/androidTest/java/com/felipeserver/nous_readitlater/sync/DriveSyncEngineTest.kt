package com.felipeserver.nous_readitlater.sync

import android.content.Context
import android.util.Log
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class DriveSyncEngineTest {
    @Test
    fun uploadsIndependentArticlesInParallelWithinLimitAndReportsElapsedTime() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val repository = ArticleRepository(context, db.articleDao(), emptyList(), database = db, syncPreferences = testPreferences(context))
        val accountId = "parallel-upload-${UUID.randomUUID()}"
        val remote = MemoryDriveTransport().apply {
            trackCreates = true
            createDelayMs = 60
        }
        repeat(8) { index -> repository.captureSharedContent("# Upload $index\n\nBody $index") }
        repository.beginSync(accountId)
        try {
            val startedAt = System.nanoTime()
            DriveSyncEngine(context, accountId, remote, repository).sync()
            val elapsedMs = (System.nanoTime() - startedAt) / 1_000_000
            assertTrue("Independent article uploads should overlap", remote.maxConcurrentCreates > 1)
            assertTrue("Upload concurrency must stay bounded", remote.maxConcurrentCreates <= 4)
            assertTrue(repository.readPendingSync(accountId).isEmpty())
            Log.i("DriveSyncBenchmark", "8 articles: elapsed=${elapsedMs}ms, createCalls=${remote.createCalls}, peakConcurrentCreates=${remote.maxConcurrentCreates}, perCreateDelay=${remote.createDelayMs}ms")
        } finally {
            db.close()
            repository.disconnectSync(accountId)
        }
    }

    @Test
    fun downloadsMetadataInParallelWithinLimitAndRestoresInStableOrderAfterRetry() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val sourceRepository = ArticleRepository(context, sourceDb.articleDao(), emptyList(), database = sourceDb, syncPreferences = testPreferences(context))
        val accountId = "parallel-source-${UUID.randomUUID()}"
        val remote = MemoryDriveTransport()
        val contents = (0 until 9).associate { index ->
            sourceRepository.captureSharedContent("# Article $index\n\nBody $index") to "# Article $index\n\nBody $index"
        }
        sourceRepository.beginSync(accountId)
        val restoredDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val restoredRepository = ArticleRepository(context, restoredDb.articleDao(), emptyList(), database = restoredDb, syncPreferences = testPreferences(context))
        val restoreAccount = "parallel-restore-${UUID.randomUUID()}"
        try {
            DriveSyncEngine(context, accountId, remote, sourceRepository).sync()
            restoredRepository.beginSync(restoreAccount)
            remote.trackGets = true
            remote.failNextGet = true
            val engine = DriveSyncEngine(context, restoreAccount, remote, restoredRepository)
            try {
                engine.sync()
                throw AssertionError("Expected one transient metadata download failure")
            } catch (_: IOException) {
                // A retry on the same engine must refetch the failed metadata object.
            }
            engine.sync()

            contents.forEach { (id, markdown) ->
                assertEquals(markdown, restoredDb.articleDao().getArticle(id)?.primaryMarkdown)
            }
            assertTrue("Expected overlapping Drive GETs", remote.maxConcurrentGets > 1)
            assertTrue("Drive GET concurrency must stay bounded", remote.maxConcurrentGets <= 4)
        } finally {
            sourceDb.close()
            restoredDb.close()
            sourceRepository.disconnectSync(accountId)
            restoredRepository.disconnectSync(restoreAccount)
        }
    }

    @Test
    fun interruptedCreateIsVerifiedByIdAndRestoredToFreshRepository() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val sourceDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val sourceRepository = ArticleRepository(context, sourceDb.articleDao(), emptyList(), database = sourceDb, syncPreferences = testPreferences(context))
        val accountId = "test-${UUID.randomUUID()}"
        val content = "# Retry safe\n\nBody survives restore."
        val remote = MemoryDriveTransport().apply { failAfterPersistForJsonOnce = true }

        val articleId = sourceRepository.captureSharedContent(content)
        sourceRepository.beginSync(accountId)
        try {
            try {
                DriveSyncEngine(context, accountId, remote, sourceRepository).sync()
                throw AssertionError("Expected the first upload to be interrupted after the remote write")
            } catch (_: IOException) {
                // The remote has the file, while the local outbox and its pre-generated ID remain pending.
            }

            DriveSyncEngine(context, accountId, remote, sourceRepository).sync()
            assertEquals("The retried create must not duplicate the operation file", 1,
                remote.files.values.count { it.name.endsWith(".json") })
            assertTrue(sourceRepository.readPendingSync(accountId).isEmpty())
            sourceRepository.setReadingProgress(articleId, 0.4f)
            DriveSyncEngine(context, accountId, remote, sourceRepository).sync()

            val restoredDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
            val restoredRepository = ArticleRepository(context, restoredDb.articleDao(), emptyList(), database = restoredDb, syncPreferences = testPreferences(context))
            val restoreAccount = "restore-${UUID.randomUUID()}"
            try {
                restoredRepository.beginSync(restoreAccount)
                val progress = mutableListOf<DriveDownloadProgress>()
                DriveSyncEngine(context, restoreAccount, remote, restoredRepository) { progress += it }.sync()
                val restored = restoredDb.articleDao().getArticle(articleId)
                assertNotNull("A fresh account should import the remote article", restored)
                assertEquals(content, restored?.primaryMarkdown)
                assertEquals(0.4f, restored?.readProgress ?: 0f, 0.001f)
                assertTrue(progress.contains(DriveDownloadProgress(total = 1, completed = 0)))
                assertEquals(DriveDownloadProgress(total = 1, completed = 1), progress.last())
            } finally {
                restoredDb.close()
                restoredRepository.disconnectSync(restoreAccount)
            }
        } finally {
            sourceDb.close()
            sourceRepository.disconnectSync(accountId)
        }
    }
}

private fun testPreferences(context: Context) =
    context.getSharedPreferences("drive-sync-test-${UUID.randomUUID()}", Context.MODE_PRIVATE)

private class MemoryDriveTransport : DriveSyncTransport {
    data class StoredFile(val id: String, val name: String, val mime: String, val bytes: ByteArray)
    val files = linkedMapOf<String, StoredFile>()
    private val nextId = AtomicInteger()
    var failAfterPersistForJsonOnce = false
    var trackGets = false
    var failNextGet = false
    var trackCreates = false
    var createDelayMs = 0L
    private val activeCreates = AtomicInteger()
    private val peakCreates = AtomicInteger()
    private val totalCreates = AtomicInteger()
    val maxConcurrentCreates: Int get() = peakCreates.get()
    val createCalls: Int get() = totalCreates.get()
    private val activeGets = AtomicInteger()
    private val peakGets = AtomicInteger()
    val maxConcurrentGets: Int get() = peakGets.get()

    override suspend fun generateId(): String = "remote-${nextId.incrementAndGet()}"

    override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        totalCreates.incrementAndGet()
        val active = if (trackCreates) activeCreates.incrementAndGet() else 0
        if (trackCreates) peakCreates.updateAndGet { maxOf(it, active) }
        try {
            if (createDelayMs > 0) delay(createDelayMs)
            synchronized(files) {
                if (files.containsKey(id)) throw DriveApiException(409, "File id already exists")
                files[id] = StoredFile(id, name, mime, bytes.copyOf())
            }
        } finally {
            if (trackCreates) activeCreates.decrementAndGet()
        }
        if (failAfterPersistForJsonOnce && name.endsWith(".json")) {
            failAfterPersistForJsonOnce = false
            throw IOException("Simulated disconnect after Drive persisted the file")
        }
    }

    override suspend fun get(id: String): ByteArray {
        if (trackGets) {
            val active = activeGets.incrementAndGet()
            peakGets.updateAndGet { maxOf(it, active) }
            try {
                delay(25)
                if (failNextGet) {
                    failNextGet = false
                    throw IOException("Simulated transient GET failure")
                }
                return synchronized(files) { files[id]?.bytes?.copyOf() } ?: throw DriveApiException(404, "File not found")
            } finally {
                activeGets.decrementAndGet()
            }
        }
        return synchronized(files) { files[id]?.bytes?.copyOf() } ?: throw DriveApiException(404, "File not found")
    }

    override suspend fun startCursor(): String = "cursor-0"

    override suspend fun listFiles(page: String?): DriveFilePage {
        if (page != null) return DriveFilePage(emptyList(), null)
        return DriveFilePage(synchronized(files) { files.values.map { DriveFileRef(it.id, it.name, it.mime) } }, null)
    }

    override suspend fun findFile(name: String): DriveFileRef? = synchronized(files) {
        files.values.firstOrNull { it.name == name }?.let { DriveFileRef(it.id, it.name, it.mime) }
    }

    override suspend fun changes(cursor: String): DriveChangePage = DriveChangePage(emptyList(), null, "cursor-0")
}
