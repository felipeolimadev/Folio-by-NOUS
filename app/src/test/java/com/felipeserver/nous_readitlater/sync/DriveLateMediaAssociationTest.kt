package com.felipeserver.nous_readitlater.sync

import android.app.Application
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SyncChange
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DriveLateMediaAssociationTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val account = UUID.randomUUID().toString()
    private val id = UUID.randomUUID().toString()
    private val reference = "https://example.com/image.png"
    private val markdown = "Article body\n\n![Image]($reference)"
    private val bytes = byteArrayOf(1, 2, 3)
    private val descriptor = DriveLateImage(DriveBodyStamp(id, 7L, "body-7"), reference, "image/png",
        DriveV2Codec.hash(bytes), "a".repeat(64), "pack-1")

    private suspend fun withRepository(block: suspend (ArticleDatabase, ArticleRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val prefs = context.getSharedPreferences("late-test-$account", android.content.Context.MODE_PRIVATE)
            val repository = ArticleRepository(context, db.articleDao(), emptyList(), database = db, syncPreferences = prefs)
            repository.beginSync(account)
            block(db, repository)
        } finally { db.close() }
    }

    private suspend fun seed(repository: ArticleRepository) {
        repository.applyRemoteSync(account, listOf(SyncChange(id, "body-7", 7L,
            mapOf("primaryMarkdown" to markdown, "title" to "Saved", "createdAt" to "1"))))
    }

    @Test fun futureDescriptorWaitsThenRestoresWithoutChangingBodyStampOrOutbox() = runBlocking {
        withRepository { db, repository ->
            assertEquals(LateMediaAssociation.WAIT_FOR_BODY, repository.lateMediaAssociation(account, descriptor))
            assertEquals(LateMediaRestore.WAIT_FOR_BODY, repository.restoreLateMedia(account, descriptor, bytes))
            seed(repository)
            val before = db.syncDao().states(account, id)
            val clock = db.syncDao().clock(account)
            assertEquals(LateMediaAssociation.CURRENT, repository.lateMediaAssociation(account, descriptor))
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, descriptor, bytes))
            assertEquals(LateMediaRestore.ALREADY_PRESENT, repository.restoreLateMedia(account, descriptor, bytes))
            assertArrayEquals(bytes, SyncMediaStore(context).resolveFile(id, reference)!!.readBytes())
            assertEquals(markdown, db.articleDao().getArticle(id)!!.primaryMarkdown)
            assertEquals(before.toSet(), db.syncDao().states(account, id).toSet())
            assertEquals(clock, db.syncDao().clock(account))
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun competingBodyAndTombstoneRejectOldDescriptor() = runBlocking {
        withRepository { db, repository ->
            seed(repository)
            repository.applyRemoteSync(account, listOf(SyncChange(id, "body-8", 8L,
                mapOf("primaryMarkdown" to "Edited\n\n![Image]($reference)"))))
            assertEquals(LateMediaRestore.SUPERSEDED, repository.restoreLateMedia(account, descriptor, bytes))
            val next = descriptor.copy(body = DriveBodyStamp(id, 8L, "body-8"))
            assertEquals(LateMediaAssociation.CURRENT, repository.lateMediaAssociation(account, next))
            repository.applyRemoteSync(account, listOf(SyncChange(id, "delete", 9L, mapOf("deleted" to "true"))))
            assertEquals(LateMediaRestore.SUPERSEDED, repository.restoreLateMedia(account, next, bytes))
            assertNull(db.articleDao().getArticle(id))
            assertNull(SyncMediaStore(context).resolveFile(id, reference))
        }
    }

    @Test fun accountChangeAndMissingReferenceAndLocalConflictCannotOverwrite() = runBlocking {
        withRepository { _, repository ->
            seed(repository)
            val other = descriptor.copy(reference = "https://example.com/other.png")
            assertEquals(LateMediaRestore.SUPERSEDED, repository.restoreLateMedia(account, other, bytes))
            val local = byteArrayOf(9, 8, 7)
            SyncMediaStore(context).saveRestored(id, reference, "image/png", local)
            assertEquals(LateMediaRestore.LOCAL_CONFLICT, repository.restoreLateMedia(account, descriptor, bytes))
            assertArrayEquals(local, SyncMediaStore(context).resolveFile(id, reference)!!.readBytes())
            repository.disconnectSync(account)
            assertEquals(LateMediaRestore.INACTIVE_ACCOUNT, repository.restoreLateMedia(account, descriptor, bytes))
        }
    }

    @Test fun verifiedRemoteCandidatesConvergeInBothOrdersWithoutChangingText(): Unit = runBlocking {
        withRepository { db, repository ->
            seed(repository)
            val before = db.syncDao().states(account, id).toSet()
            val candidates = listOf(bytes, byteArrayOf(9, 8, 7)).sortedBy(DriveV2Codec::hash)
            val low = candidates.first()
            val high = candidates.last()
            fun candidate(data: ByteArray) = descriptor.copy(imageHash = DriveV2Codec.hash(data))
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, candidate(high), high))
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, candidate(low), low))
            assertArrayEquals(low, SyncMediaStore(context).resolveFile(id, reference)!!.readBytes())
            val mappingDir = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(id))
            assertTrue(mappingDir.deleteRecursively())
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, candidate(low), low))
            assertEquals(LateMediaRestore.PREFERRED_LOCAL, repository.restoreLateMedia(account, candidate(high), high))
            assertArrayEquals(low, SyncMediaStore(context).resolveFile(id, reference)!!.readBytes())
            assertEquals(before, db.syncDao().states(account, id).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            // Both blobs remain intact; existing store grace applies to
            // unreferenced bytes, neither is immediately deleted.
            val blobs = java.io.File(context.filesDir, "offline-images-v1/blobs")
            assertTrue(java.io.File(blobs, DriveV2Codec.hash(high)).isFile)
        }
    }

    @Test fun witnessFromOlderBodyCannotAuthorizeReplacement(): Unit = runBlocking {
        withRepository { _, repository ->
            seed(repository)
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, descriptor, bytes))
            repository.applyRemoteSync(account, listOf(SyncChange(id, "body-8", 8L,
                mapOf("primaryMarkdown" to markdown))))
            val different = byteArrayOf(9, 8, 7)
            val next = descriptor.copy(body = DriveBodyStamp(id, 8L, "body-8"), imageHash = DriveV2Codec.hash(different))
            assertEquals(LateMediaRestore.LOCAL_CONFLICT, repository.restoreLateMedia(account, next, different))
            assertArrayEquals(bytes, SyncMediaStore(context).resolveFile(id, reference)!!.readBytes())
        }
    }

}
