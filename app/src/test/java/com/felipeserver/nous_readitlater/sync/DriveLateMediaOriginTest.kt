package com.felipeserver.nous_readitlater.sync

import android.app.Application
import android.content.Context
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
import java.io.File
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class DriveLateMediaOriginTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val account = UUID.randomUUID().toString()
    private val id = UUID.randomUUID().toString()
    private val url = "https://example.com/article"
    private val ref = "image.png"
    private val markdown = "Body\n\n![Image]($ref)"
    private val bytes = byteArrayOf(1, 2, 3)
    private fun origins(accountId: String = account) =
        DriveLateMediaOrigins(File(context.filesDir, "drive-late-origins"), accountId)

    private suspend fun exercise(block: suspend (ArticleRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            val repository = ArticleRepository(context, db.articleDao(), emptyList(), database = db,
                syncPreferences = context.getSharedPreferences("origin-$account", Context.MODE_PRIVATE))
            repository.beginSync(account)
            repository.applyRemoteSync(account, listOf(SyncChange(id, "body-7", 7L,
                mapOf("primaryMarkdown" to markdown, "url" to url, "title" to "Saved", "createdAt" to "1"))))
            block(repository)
        } finally { db.close() }
    }

    @Test fun newMappingProvesOriginalStampAndBytesAcrossReopen(): Unit = runBlocking {
        exercise { repository ->
            val binding = requireNotNull(repository.acquisitionBinding(id, url, markdown))
            val result = repository.persistAcquiredImage(id, url, markdown, binding, ref, "image/png", bytes)
            assertTrue(result.current)
            assertTrue(result.proven)
            assertEquals(3L, result.persistedSize)
            val key = origins().page("", 5).single()
            val origin = requireNotNull(origins().read(key))
            assertEquals(DriveBodyStamp(id, 7L, "body-7"), origin.body)
            assertEquals(url, origin.baseUrl)
            assertEquals(ref, origin.reference)
            assertEquals(DriveV2Codec.hash(bytes), origin.imageHash)
            val store = OfflineImageStore(File(context.filesDir, "offline-images-v1"))
            assertTrue(origin.matches(requireNotNull(store.resolve(id, ref))))
            assertTrue(origins("other-account").page("", 5).isEmpty())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun preexistingImageCannotBePromotedByAcquisition(): Unit = runBlocking {
        exercise { repository ->
            SyncMediaStore(context).saveRestored(id, ref, "image/png", byteArrayOf(8, 9, 7))
            val binding = requireNotNull(repository.acquisitionBinding(id, url, markdown))
            val result = repository.persistAcquiredImage(id, url, markdown, binding, ref, "image/png", bytes)
            assertTrue(result.current)
            assertFalse(result.proven)
            assertTrue(origins().page("", 5).isEmpty())
            assertArrayEquals(byteArrayOf(8, 9, 7), SyncMediaStore(context).resolveFile(id, ref)!!.readBytes())
        }
    }

    @Test fun stampChangeEvenWithSameMarkdownAndAccountChangeRejectStaleFetch(): Unit = runBlocking {
        exercise { repository ->
            val binding = requireNotNull(repository.acquisitionBinding(id, url, markdown))
            repository.applyRemoteSync(account, listOf(SyncChange(id, "body-8", 8L, mapOf("primaryMarkdown" to markdown))))
            assertFalse(repository.persistAcquiredImage(id, url, markdown, binding, ref, "image/png", bytes).current)
            val next = requireNotNull(repository.acquisitionBinding(id, url, markdown))
            repository.disconnectSync(account)
            assertFalse(repository.persistAcquiredImage(id, url, markdown, next, ref, "image/png", bytes).current)
            assertNull(SyncMediaStore(context).resolveFile(id, ref))
            assertTrue(origins().page("", 5).isEmpty())
            val local = repository.persistAcquiredImage(id, url, markdown, null, ref, "image/png", bytes)
            assertTrue(local.current)
            assertFalse(local.proven)
        }
    }
}
