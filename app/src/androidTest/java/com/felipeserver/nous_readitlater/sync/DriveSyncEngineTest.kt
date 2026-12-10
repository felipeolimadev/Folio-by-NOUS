package com.felipeserver.nous_readitlater.sync

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DriveSyncEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun device(): Pair<ArticleDatabase, ArticleRepository> {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val prefs = context.getSharedPreferences("v2-test-" + UUID.randomUUID(), Context.MODE_PRIVATE)
        return db to ArticleRepository(context, db.articleDao(), emptyList(), database = db, syncPreferences = prefs)
    }
    private fun account() = "v2-test-" + UUID.randomUUID()

    @Test fun manyArticlesUseOneSegmentAndRestoreWithoutLegacyFiles() = runBlocking {
        val remote = MemoryDriveTransport()
        remote.create("legacy", "legacy-operation.json", "application/json", "not a V2 object".encodeToByteArray())
        val (sourceDb, source) = device()
        val (targetDb, target) = device()
        val a = account()
        val b = account()
        try {
            val articles = (1..20).associate { i -> source.captureSharedContent("# Article $i\nBody $i") to "# Article $i\nBody $i" }
            source.beginSync(a)
            DriveSyncEngine(context, a, remote, source).sync()
            assertEquals(1, remote.files.values.count { it.name.startsWith("folio-v2-segment-") })
            assertEquals(1, remote.reservations)
            assertTrue(source.readPendingSync(a).isEmpty())
            target.beginSync(b)
            DriveSyncEngine(context, b, remote, target).sync()
            articles.forEach { (id, body) -> assertEquals(body, targetDb.articleDao().getArticle(id)?.primaryMarkdown) }
            assertFalse("V1 content must never be downloaded", "legacy" in remote.downloaded)
        } finally { sourceDb.close(); targetDb.close() }
    }

    @Test fun crashAfterRemoteCreateRetriesStableIdAndDeletesPropagate() = runBlocking {
        val remote = MemoryDriveTransport()
        val (sourceDb, source) = device()
        val (targetDb, target) = device()
        val a = account(); val b = account()
        try {
            val article = source.captureSharedContent("# Retry safe\nBody")
            source.beginSync(a)
            remote.failAfterCreate = true
            try {
                DriveSyncEngine(context, a, remote, source).sync()
                fail("Expected simulated interruption")
            } catch (_: IOException) { }
            assertFalse(source.readPendingSync(a).isEmpty())
            DriveSyncEngine(context, a, remote, source).sync()
            assertEquals(1, remote.files.values.count { it.name.startsWith("folio-v2-segment-") })
            assertTrue(source.readPendingSync(a).isEmpty())
            target.beginSync(b)
            DriveSyncEngine(context, b, remote, target).sync()
            assertNotNull(targetDb.articleDao().getArticle(article))
            source.setReadingProgress(article, 0.7f)
            DriveSyncEngine(context, a, remote, source).sync()
            DriveSyncEngine(context, b, remote, target).sync()
            assertEquals(0.7f, targetDb.articleDao().getArticle(article)!!.readProgress, 0.001f)
            source.delete(article)
            DriveSyncEngine(context, a, remote, source).sync()
            DriveSyncEngine(context, b, remote, target).sync()
            assertNull(targetDb.articleDao().getArticle(article))
        } finally { sourceDb.close(); targetDb.close() }
    }

    @Test fun freshRestoreUsesSnapshotThenUncoveredDelta() = runBlocking {
        val remote = MemoryDriveTransport()
        val (sourceDb, source) = device()
        val (targetDb, target) = device()
        val a = account(); val b = account()
        try {
            val id = source.captureSharedContent("# Snapshot\nBody")
            source.beginSync(a)
            DriveSyncEngine(context, a, remote, source, snapshotInterval = 2).sync()
            source.setReadingProgress(id, 0.4f)
            DriveSyncEngine(context, a, remote, source, snapshotInterval = 2).sync()
            assertEquals(1, remote.files.values.count { it.name.startsWith("folio-v2-snapshot-") })
            val covered = remote.files.filterValues { it.name.startsWith("folio-v2-segment-") }.keys.toSet()
            source.setReadingProgress(id, 0.9f)
            DriveSyncEngine(context, a, remote, source, snapshotInterval = 2).sync()
            remote.downloaded.clear()
            target.beginSync(b)
            DriveSyncEngine(context, b, remote, target).sync()
            assertEquals("# Snapshot\nBody", targetDb.articleDao().getArticle(id)?.primaryMarkdown)
            assertEquals(0.9f, targetDb.articleDao().getArticle(id)!!.readProgress, 0.001f)
            assertTrue(covered.none { it in remote.downloaded })
        } finally { sourceDb.close(); targetDb.close() }
    }
}

private class MemoryDriveTransport : DriveSyncTransport {
    data class Entry(val name: String, val mime: String, val bytes: ByteArray)
    val files = linkedMapOf<String, Entry>()
    val downloaded = mutableSetOf<String>()
    var reservations = 0
    var failAfterCreate = false
    private var nextId = 0
    override suspend fun generateId(): String = generateIds(1).single()
    override suspend fun generateIds(count: Int): List<String> {
        reservations++
        return List(count) { "id-" + ++nextId }
    }
    override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        synchronized(files) {
            if (id in files) throw DriveApiException(409, "exists")
            files[id] = Entry(name, mime, bytes.copyOf())
        }
        if (failAfterCreate && name.startsWith("folio-v2-segment-")) {
            failAfterCreate = false
            throw IOException("Persisted before connection failed")
        }
    }
    override suspend fun get(id: String): ByteArray = synchronized(files) {
        downloaded += id
        files[id]?.bytes?.copyOf() ?: throw DriveApiException(404, "missing")
    }
    override suspend fun startCursor(): String = synchronized(files) { files.size.toString() }
    override suspend fun listFiles(page: String?): DriveFilePage = synchronized(files) {
        DriveFilePage(files.entries.mapIndexed { index, (id, e) ->
            DriveFileRef(id, e.name, e.mime, index.toString().padStart(8, '0'))
        }, null)
    }
    override suspend fun findFile(name: String): DriveFileRef? = synchronized(files) {
        files.entries.firstOrNull { it.value.name == name }?.let { DriveFileRef(it.key, it.value.name, it.value.mime) }
    }
    override suspend fun changes(cursor: String): DriveChangePage = synchronized(files) {
        DriveChangePage(files.entries.drop(cursor.toInt()).map { DriveChangeRef(it.key, it.value.name, false) }, null, files.size.toString())
    }
}
