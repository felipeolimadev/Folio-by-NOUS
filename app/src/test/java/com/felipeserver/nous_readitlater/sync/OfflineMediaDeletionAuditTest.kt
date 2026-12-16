package com.felipeserver.nous_readitlater.sync

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleEntity
import com.felipeserver.nous_readitlater.data.SyncOutboxEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class OfflineMediaDeletionAuditTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun deletionMarkerRequiresGraceAndAuthenticIdentity() {
        val directory = temp.newFolder()
        val audit = OfflineMediaDeletionAudit(directory)
        audit.record("article-a")
        val key = offlineImageDigest("article-a")
        val now = System.currentTimeMillis() + 1000L
        val grace = 60_000L
        assertEquals(listOf(key), audit.page("", 5))
        assertTrue(audit.page(key, 5).isEmpty())
        assertNull(audit.eligibleId(key, now, grace))
        val file = File(directory, key)
        assertTrue(file.setLastModified(now - 2 * grace))
        assertEquals("article-a", OfflineMediaDeletionAudit(directory).eligibleId(key, now, grace))
        file.writeText("article-b")
        assertTrue(file.setLastModified(now - 2 * grace))
        assertNull(audit.eligibleId(key, now, grace))
    }

    @Test fun deletionPruneWaitsForLiveRowAndOutboxAndPreservesSharedBlob() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val root = temp.newFolder()
            val store = OfflineImageStore(root)
            val bytes = byteArrayOf(1, 2, 3)
            store.put("a", "image", "image/png", bytes)
            store.put("b", "image", "image/png", bytes)
            val grace = 60_000L
            val now = System.currentTimeMillis() + 1000L
            File(root, "refs").walkTopDown().filter { it.isFile }.forEach {
                assertTrue(it.setLastModified(now - 2 * grace))
            }
            db.articleDao().upsertArticle(ArticleEntity("a", null, "Live", null, null, "text", null, "Body", null, 1L))
            assertEquals(0, auditDeletedArticleMedia(db, store, "a", now, grace))
            db.articleDao().deleteArticle("a")
            db.syncDao().append(SyncOutboxEntity("op", "other-account", "a", 1L, "{}", 1L))
            assertEquals(0, auditDeletedArticleMedia(db, store, "a", now, grace))
            assertNotNull(store.resolve("a", "image"))
            db.syncDao().acknowledge("other-account", listOf("op"))
            assertEquals(1, auditDeletedArticleMedia(db, store, "a", now, grace))
            assertNull(store.resolve("a", "image"))
            assertArrayEquals(bytes, store.resolve("b", "image")!!.file.readBytes())
            assertEquals(0L, store.collectOrphanedBlobs(now, grace))
        } finally { db.close() }
    }
}
