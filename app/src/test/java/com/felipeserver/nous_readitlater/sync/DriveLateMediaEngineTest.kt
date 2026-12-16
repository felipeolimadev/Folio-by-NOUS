package com.felipeserver.nous_readitlater.sync

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DriveLateMediaEngineTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val account = UUID.randomUUID().toString()
    private val article = UUID.randomUUID().toString()
    private val reference = "https://example.com/image.png"
    private val markdown = "Saved article\n\n![Image]($reference)"
    private val image = SyncLocalImage(reference, "image/png", byteArrayOf(1, 2, 3))
    private val pack = DriveV2Codec.mediaPack(listOf(image))
    private val descriptor = DriveLateImage(DriveBodyStamp(article, 7L, "body-7"),
        reference, image.mimeType, DriveV2Codec.hash(image.bytes), DriveV2Codec.hash(pack), "pack-1")

    private fun segment(): ByteArray = DriveV2Codec.encode(JSONObject()
        .put("version", 2).put("kind", "segment").put("ops", DriveV2Codec.array(listOf(
            JSONObject().put("articleId", article).put("operationId", "body-7").put("revision", 7L)
                .put("fields", JSONObject().put("primaryMarkdown", markdown)
                    .put("title", "Saved").put("createdAt", "1"))
        ))))

    private suspend fun seedText(drive: MemoryDrive) {
        val bytes = segment()
        drive.create("segment-1", "folio-v2-segment-" + DriveV2Codec.hash(bytes), "application/gzip", bytes)
    }

    private suspend fun seedMedia(drive: MemoryDrive) {
        drive.create("pack-1", "folio-v2-pack-" + descriptor.packHash, "application/zip", pack)
        val bytes = descriptor.encode()
        drive.create("descriptor-1", DriveLateMediaCodec.name(bytes), "application/gzip", bytes)
    }

    private suspend fun withRepository(block: suspend (ArticleDatabase, ArticleRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val repository = ArticleRepository(context, db.articleDao(), emptyList(), database = db,
                syncPreferences = context.getSharedPreferences("late-engine-$account", Context.MODE_PRIVATE))
            repository.beginSync(account)
            block(db, repository)
        } finally { db.close() }
    }

    @Test fun textFirstThenLateImageOnIncrementalCursor() : Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertNull(SyncMediaStore(context).resolveFile(article, reference))
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, SyncMediaStore(context).resolveFile(article, reference)!!.readBytes())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse("descriptor-1" in drive.downloaded)
            assertFalse("pack-1" in drive.downloaded)
        }
    }

    @Test fun futureDescriptorAndMalformedObjectDoNotPreventTextRestore() : Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedMedia(drive)
            drive.create("invalid-1", DriveLateMediaCodec.PREFIX + "0".repeat(64), "application/gzip", byteArrayOf(0))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertNull(db.articleDao().getArticle(article))
            assertFalse("pack-1" in drive.downloaded)
            seedText(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertArrayEquals(image.bytes, SyncMediaStore(context).resolveFile(article, reference)!!.readBytes())
            assertEquals(1, drive.downloaded.count { it == "invalid-1" })
        }
    }

    @Test fun upgradingExistingCursorDiscoversPreviouslyIgnoredObjects() : Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            // Existing V2 client had already seen all changes but did not
            // recognize descriptors. Simulate the persisted text and cursor.
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to markdown, "title" to "Saved", "createdAt" to "1"))))
            prefs.edit().putString("cursor", drive.files.size.toString())
                .putStringSet("seen", setOf("segment-1")).commit()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, SyncMediaStore(context).resolveFile(article, reference)!!.readBytes())
            assertTrue(prefs.getBoolean("late_inbox_discovered", false))
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertFalse("segment-1" in drive.downloaded)
        }
    }

    private class MemoryDrive : DriveSyncTransport {
        data class Entry(val name: String, val bytes: ByteArray)
        val files = linkedMapOf<String, Entry>()
        val downloaded = mutableListOf<String>()
        private var next = 0
        override suspend fun generateId() = "generated-" + ++next
        override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
            if (files.containsKey(id)) throw DriveApiException(409, "exists")
            files[id] = Entry(name, bytes.copyOf())
        }
        override suspend fun get(id: String): ByteArray = synchronized(downloaded) {
            downloaded += id
            files.getValue(id).bytes.copyOf()
        }
        override suspend fun startCursor() = files.size.toString()
        override suspend fun listFiles(page: String?) = DriveFilePage(files.map { (id, entry) ->
            DriveFileRef(id, entry.name)
        }, null)
        override suspend fun findFile(name: String) = files.entries.firstOrNull { it.value.name == name }
            ?.let { DriveFileRef(it.key, it.value.name) }
        override suspend fun changes(cursor: String) = DriveChangePage(files.entries.drop(cursor.toInt()).map {
            DriveChangeRef(it.key, it.value.name, false)
        }, null, files.size.toString())
    }
}
