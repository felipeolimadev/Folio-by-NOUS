package com.felipeserver.nous_readitlater.sync

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.work.*
import androidx.work.testing.WorkManagerTestInitHelper
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.data.SyncChange
import com.sun.net.httpserver.HttpServer
import kotlinx.coroutines.runBlocking
import okhttp3.Dns
import okhttp3.OkHttpClient
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/** Real WorkManager database/worker, Room, HTTP and persistent media.
 * Only constraint signals and DNS are test fixtures; no OAuth worker runs. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OfflineImageWorkerTest {
    @Test fun constrainedUniqueAcquisitionPersistsBothImagesAndCoalescesDriveWakeup(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val id = UUID.randomUUID().toString()
        val account = UUID.randomUUID().toString()
        val refs = listOf("first.png", "second.png")
        val markdown = refs.joinToString("\n\n") { "![Fixture]($it)" }
        val db = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val repository = ArticleRepository(context, db.articleDao(), emptyList(), database = db,
            syncPreferences = context.getSharedPreferences("worker-$account", Context.MODE_PRIVATE))
        val bitmap = Bitmap.createBitmap(32, 16, Bitmap.Config.ARGB_8888)
        val bytes = try {
            bitmap.eraseColor(android.graphics.Color.GREEN)
            ByteArrayOutputStream().use {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it))
                it.toByteArray()
            }
        } finally { bitmap.recycle() }
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        for (ref in refs) server.createContext("/" + ref) { exchange ->
            requests.incrementAndGet()
            exchange.responseHeaders.add("Content-Type", "image/png")
            exchange.sendResponseHeaders(200, bytes.size.toLong())
            exchange.responseBody.use { it.write(bytes) }
        }
        server.start()
        val prefs = context.getSharedPreferences("drive_sync_session", Context.MODE_PRIVATE)
        try {
            val url = "http://fixture.test:" + server.address.port + "/article"
            repository.beginSync(account)
            repository.applyRemoteSync(account, listOf(SyncChange(id, "body-7", 7L,
                mapOf("primaryMarkdown" to markdown, "url" to url, "title" to "Fixture", "createdAt" to "1"))))
            val before = db.syncDao().states(account, id).toSet()
            // Mark only the synthetic session active, without triggering the
            // real OAuth worker. Its work remains constrained in the test.
            check(prefs.edit().putString("subject", account).putString("email", "fixture@example.invalid").commit())
            val fetcher = OfflineImageFetcher(OkHttpClient.Builder()
                .proxy(Proxy.NO_PROXY).followRedirects(false).followSslRedirects(false)
                .dns(object : Dns {
                    override fun lookup(hostname: String): List<InetAddress> {
                        require(hostname == "fixture.test")
                        return listOf(InetAddress.getByName("127.0.0.1"))
                    }
                }).build())
            val factory = object : WorkerFactory() {
                override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters): ListenableWorker? =
                    if (workerClassName == OfflineImageWorker::class.java.name)
                        OfflineImageWorker(appContext, workerParameters) { OfflineImageWorkerDependencies(db, repository, fetcher) }
                    else null
            }
            WorkManagerTestInitHelper.initializeTestWorkManager(context, Configuration.Builder().setWorkerFactory(factory).build())
            val manager = WorkManager.getInstance(context)
            val name = "folio-offline-images:" + id
            fun work() = manager.getWorkInfosForUniqueWork(name).get(10, TimeUnit.SECONDS)
            OfflineImageWorker.enqueue(context, id, await = true)
            OfflineImageWorker.enqueue(context, id, await = true)
            val queued = work().single()
            assertEquals(WorkInfo.State.ENQUEUED, queued.state)
            assertEquals(0, requests.get())
            val attempts = OfflineImageAttempts(File(context.filesDir, "offline-images-v1/attempts"))
            val revision = attempts.revision(url, markdown)
            assertFalse(attempts.attempted(id, revision))
            requireNotNull(WorkManagerTestInitHelper.getTestDriver(context)).setAllConstraintsMet(queued.id)
            val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25)
            var result = work().single()
            while (!result.state.isFinished && System.nanoTime() < deadline) {
                Thread.sleep(50)
                result = work().single()
            }
            assertEquals(WorkInfo.State.SUCCEEDED, result.state)
            assertEquals(2, requests.get())
            assertTrue(attempts.attempted(id, revision))
            val media = SyncMediaStore(context)
            for (ref in refs) assertArrayEquals(bytes, requireNotNull(media.resolveFile(id, ref)).readBytes())
            val origins = DriveLateMediaOrigins(File(context.filesDir, "drive-late-origins"), account)
            assertEquals(refs.toSet(), origins.page("", 8).map { requireNotNull(origins.read(it)).reference }.toSet())
            assertEquals(before, db.syncDao().states(account, id).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            val wakeup = manager.getWorkInfosForUniqueWork("nous_drive_sync:now:" + account).get(10, TimeUnit.SECONDS).single()
            assertEquals(WorkInfo.State.ENQUEUED, wakeup.state)
            assertEquals(2, requests.get())
        } finally {
            prefs.edit().clear().commit()
            server.stop(0)
            db.close()
        }
    }
}
