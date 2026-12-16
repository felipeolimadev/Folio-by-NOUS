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

    @Test fun provenAcquisitionPublishesWithoutNewTextRevisionAndRestoresOnFreshClient(): Unit = runBlocking {
        val drive = MemoryDrive()
        val url = "https://example.com/article"
        // Capture the same body through the real engine, then acquire media.
        val sourceDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        val targetDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
        try {
            fun repository(db: ArticleDatabase, name: String) = ArticleRepository(context, db.articleDao(), emptyList(),
                database = db, syncPreferences = context.getSharedPreferences(name, Context.MODE_PRIVATE))
            val source = repository(sourceDb, "late-publish-$account")
            val target = repository(targetDb, "late-target-$account")
            source.beginSync(account)
            val text = DriveV2Codec.decode(segment())
            text.getJSONArray("ops").getJSONObject(0).getJSONObject("fields").put("url", url)
            val textBytes = DriveV2Codec.encode(text)
            drive.create("segment-1", "folio-v2-segment-" + DriveV2Codec.hash(textBytes), "application/gzip", textBytes)
            DriveSyncEngine(context, account, drive, source).sync()
            val before = sourceDb.syncDao().states(account, article).toSet()
            val binding = requireNotNull(source.acquisitionBinding(article, url, markdown))
            assertTrue(source.persistAcquiredImage(article, url, markdown, binding, reference, image.mimeType, image.bytes).proven)
            DriveSyncEngine(context, account, drive, source).sync()
            assertEquals(1, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            assertEquals(1, drive.files.values.count { it.name.startsWith("folio-v2-segment-") })
            assertEquals(before, sourceDb.syncDao().states(account, article).toSet())
            assertTrue(source.readPendingSync(account).isEmpty())
            val count = drive.files.size
            DriveSyncEngine(context, account, drive, source).sync()
            assertEquals(count, drive.files.size)
            // Two isolated DBs and account-scoped sync journals share the
            // test process filesystem. Remove only this fixture's mapping
            // to prove restoration rather than accidental local reuse.
            val refs = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article))
            assertTrue(refs.deleteRecursively())
            assertNull(SyncMediaStore(context).resolveFile(article, reference))
            val targetAccount = "target-$account"
            target.beginSync(targetAccount)
            DriveSyncEngine(context, targetAccount, drive, target).sync()
            assertEquals(markdown, targetDb.articleDao().getArticle(article)!!.primaryMarkdown)
            assertArrayEquals(image.bytes, SyncMediaStore(context).resolveFile(article, reference)!!.readBytes())
            assertTrue(target.readPendingSync(targetAccount).isEmpty())
        } finally {
            sourceDb.close()
            targetDb.close()
        }
    }

    @Test fun staleOriginCannotPublishAfterBodyChangeWithSameReference(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            val url = "https://example.com/article"
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to markdown, "url" to url, "createdAt" to "1"))))
            val binding = requireNotNull(repository.acquisitionBinding(article, url, markdown))
            assertTrue(repository.persistAcquiredImage(article, url, markdown, binding, reference, image.mimeType, image.bytes).proven)
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-8", 8L, mapOf("primaryMarkdown" to markdown))))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(drive.files.isEmpty())
        }
    }

    @Test fun boundedPublicationRequestsContinuationOnlyUntilEndOfPass(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            val url = "https://example.com/article"
            val refs = (1..9).map { "https://example.com/image-$it.png" }
            val body = refs.joinToString("\n\n") { "![Image]($it)" }
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to body, "url" to url, "createdAt" to "1"))))
            val binding = requireNotNull(repository.acquisitionBinding(article, url, body))
            for (ref in refs) assertTrue(repository.persistAcquiredImage(article, url, body, binding,
                ref, image.mimeType, image.bytes).proven)
            val before = db.syncDao().states(account, article).toSet()
            assertTrue(DriveSyncEngine(context, account, drive, repository).sync())
            assertEquals(8, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            assertFalse(DriveSyncEngine(context, account, drive, repository).sync())
            assertEquals(9, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            val packs = drive.files.filterValues { it.name.startsWith("folio-v2-pack-") }
            assertEquals(1, packs.size)
            val attachments = drive.files.values.filter { it.name.startsWith(DriveLateMediaCodec.PREFIX) }
                .map { DriveLateMediaCodec.decode(it.name, it.bytes) }
            assertEquals(setOf(packs.keys.single()), attachments.map { it.packId }.toSet())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun matchingRemotePackIsReusedButFalseHashNameIsNotTrusted(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            val url = "https://example.com/article"
            val refs = listOf("https://example.com/a.png", "https://example.com/b.png")
            val body = refs.joinToString("\n\n") { "![Image]($it)" }
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to body, "url" to url, "createdAt" to "1"))))
            val binding = requireNotNull(repository.acquisitionBinding(article, url, body))
            val secondBytes = byteArrayOf(9, 8, 7)
            assertTrue(repository.persistAcquiredImage(article, url, body, binding, refs[0], image.mimeType, image.bytes).proven)
            assertTrue(repository.persistAcquiredImage(article, url, body, binding, refs[1], image.mimeType, secondBytes).proven)
            val validPack = DriveV2Codec.mediaPack(listOf(image))
            val otherPack = DriveV2Codec.mediaPack(listOf(image.copy(bytes = secondBytes)))
            drive.create("valid-pack", "folio-v2-pack-" + DriveV2Codec.hash(validPack), "application/zip", validPack)
            drive.create("false-pack", "folio-v2-pack-" + DriveV2Codec.hash(otherPack), "application/zip", byteArrayOf(0))
            DriveSyncEngine(context, account, drive, repository).sync()
            val attachments = drive.files.values.filter { it.name.startsWith(DriveLateMediaCodec.PREFIX) }
                .map { DriveLateMediaCodec.decode(it.name, it.bytes) }.associateBy { it.reference }
            assertEquals("valid-pack", attachments.getValue(refs[0]).packId)
            assertNotEquals("false-pack", attachments.getValue(refs[1]).packId)
            assertArrayEquals(otherPack, drive.files.getValue(attachments.getValue(refs[1]).packId).bytes)
            assertArrayEquals(byteArrayOf(0), drive.files.getValue("false-pack").bytes)
            assertEquals(3, drive.files.values.count { it.name.startsWith("folio-v2-pack-") })
            assertTrue("valid-pack" in drive.downloaded && "false-pack" in drive.downloaded)
        }
    }

    @Test fun publishedLocalCandidateCanConvergeButUnpublishedCandidateIsProtected(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            val url = "https://example.com/article"
            val candidates = listOf(image.bytes, byteArrayOf(9, 8, 7)).sortedBy(DriveV2Codec::hash)
            val low = candidates.first()
            val high = candidates.last()
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to markdown, "url" to url, "createdAt" to "1"))))
            val binding = requireNotNull(repository.acquisitionBinding(article, url, markdown))
            assertTrue(repository.persistAcquiredImage(article, url, markdown, binding,
                reference, image.mimeType, high).proven)
            val competing = descriptor.copy(imageHash = DriveV2Codec.hash(low))
            assertEquals(LateMediaRestore.LOCAL_CONFLICT, repository.restoreLateMedia(account, competing, low))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(1, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            val before = db.syncDao().states(account, article).toSet()
            val lowPack = DriveV2Codec.mediaPack(listOf(image.copy(bytes = low)))
            val remote = competing.copy(packHash = DriveV2Codec.hash(lowPack), packId = "competing-pack")
            drive.create(remote.packId, "folio-v2-pack-" + remote.packHash, "application/zip", lowPack)
            val raw = remote.encode()
            drive.create("competing-descriptor", DriveLateMediaCodec.name(raw), "application/gzip", raw)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(low, SyncMediaStore(context).resolveFile(article, reference)!!.readBytes())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun completedReceiptRepairsCorruptBlobAndMissingMappingWithoutNewText(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val media = SyncMediaStore(context)
            val blob = requireNotNull(media.resolveFile(article, reference))
            blob.writeBytes(byteArrayOf(9, 9, 9))
            assertNull(media.resolveFile(article, reference))
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertTrue("pack-1" in drive.downloaded)
            assertFalse("descriptor-1" in drive.downloaded)
            val refs = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article))
            assertTrue(refs.deleteRecursively())
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertTrue("pack-1" in drive.downloaded)
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse("pack-1" in drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun receiptAuditDoesNotRestoreSupersededBodyOrResurrectDeletion(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val refs = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article))
            assertTrue(refs.deleteRecursively())
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-8", 8L, mapOf("primaryMarkdown" to markdown))))
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse("pack-1" in drive.downloaded)
            assertNull(SyncMediaStore(context).resolveFile(article, reference))
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "delete-9", 9L, mapOf("deleted" to "true"))))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertNull(db.articleDao().getArticle(article))
            assertFalse("pack-1" in drive.downloaded)
        }
    }

    @Test fun receiptAuditRestoresPreferredCandidateAfterVerifiedFallback(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            val candidates = listOf(image.bytes, byteArrayOf(9, 8, 7)).sortedBy(DriveV2Codec::hash)
            val low = candidates.first()
            val high = candidates.last()
            suspend fun addCandidate(id: String, bytes: ByteArray): DriveLateImage {
                val packed = DriveV2Codec.mediaPack(listOf(image.copy(bytes = bytes)))
                val candidate = descriptor.copy(imageHash = DriveV2Codec.hash(bytes),
                    packHash = DriveV2Codec.hash(packed), packId = "pack-" + id)
                drive.create(candidate.packId, "folio-v2-pack-" + candidate.packHash, "application/zip", packed)
                val raw = candidate.encode()
                drive.create("descriptor-" + id, DriveLateMediaCodec.name(raw), "application/gzip", raw)
                return candidate
            }
            val winner = addCandidate("low", low)
            val fallback = addCandidate("high", high)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val media = SyncMediaStore(context)
            assertArrayEquals(low, requireNotNull(media.resolveFile(article, reference)).readBytes())
            val mapping = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article))
            assertTrue(mapping.deleteRecursively())
            // Model a valid, verified fallback restored by an independent
            // earlier page before the winning receipt is audited.
            assertEquals(LateMediaRestore.STORED, repository.restoreLateMedia(account, fallback, high))
            assertTrue(repository.lateMediaNeedsRepair(account, winner))
            assertFalse(repository.lateMediaNeedsRepair(account, fallback))
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(low, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertTrue(winner.packId in drive.downloaded)
            assertFalse(fallback.packId in drive.downloaded)
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse(winner.packId in drive.downloaded || fallback.packId in drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun receiptAuditProtectsUnprovenValidMappingEvenWhenRemoteOutranksIt(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            val candidates = listOf(image.bytes, byteArrayOf(9, 8, 7)).sortedBy(DriveV2Codec::hash)
            val low = candidates.first()
            val high = candidates.last()
            val packed = DriveV2Codec.mediaPack(listOf(image.copy(bytes = low)))
            val remote = descriptor.copy(imageHash = DriveV2Codec.hash(low),
                packHash = DriveV2Codec.hash(packed))
            drive.create(remote.packId, "folio-v2-pack-" + remote.packHash, "application/zip", packed)
            val raw = remote.encode()
            drive.create("descriptor-1", DriveLateMediaCodec.name(raw), "application/gzip", raw)
            DriveSyncEngine(context, account, drive, repository).sync()
            val media = SyncMediaStore(context)
            media.saveRestored(article, reference, image.mimeType, high)
            assertFalse(repository.lateMediaNeedsRepair(account, remote))
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(high, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertFalse(remote.packId in drive.downloaded)
        }
    }

    @Test fun damagedCompletedReceiptReconstructedAndImageRestored(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val key = DriveLateMediaCodec.name(descriptor.encode()).removePrefix(DriveLateMediaCodec.PREFIX)
            val completed = java.io.File(context.filesDir,
                "drive-late-inbox/" + DriveV2Codec.hash(account.encodeToByteArray()) + "/completed/" + key)
            assertTrue(completed.isFile)
            completed.writeBytes(byteArrayOf(0))
            val refs = java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article))
            assertTrue(refs.deleteRecursively())
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(descriptor.encode(), completed.readBytes())
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertTrue("descriptor-1" in drive.downloaded && "pack-1" in drive.downloaded)
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse("descriptor-1" in drive.downloaded || "pack-1" in drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun damagedPendingRecordRepairedAfterFutureBodyArrives(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val key = DriveLateMediaCodec.name(descriptor.encode()).removePrefix(DriveLateMediaCodec.PREFIX)
            val pending = java.io.File(context.filesDir,
                "drive-late-inbox/" + DriveV2Codec.hash(account.encodeToByteArray()) + "/pending/" + key)
            assertTrue(pending.isFile)
            pending.writeBytes(byteArrayOf(0))
            seedText(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertFalse(pending.exists())
        }
    }

    @Test fun missingOriginalPackUsesOnlyVerifiedExactHashAlternative(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            drive.unavailable.add("pack-1")
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.create("false-copy", name, "application/zip", byteArrayOf(0))
            drive.create("good-copy", name, "application/zip", pack)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertTrue("pack-1" in drive.downloaded && "good-copy" in drive.downloaded)
            assertTrue(repository.readPendingSync(account).isEmpty())
            assertEquals(3, drive.files.values.count { it.name == name })
        }
    }

    @Test fun corruptPackWithoutVerifiedCopyKeepsPendingThenRecovers(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            try {
                DriveSyncEngine(context, account, drive, repository).sync()
                fail("Expected unavailable verified pack")
            } catch (_: java.io.IOException) {}
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertNull(SyncMediaStore(context).resolveFile(article, reference))
            val before = db.syncDao().states(account, article).toSet()
            val inbox = DriveLateMediaInbox(java.io.File(context.filesDir, "drive-late-inbox"), account)
            assertEquals(1, inbox.page("", 5).size)
            drive.create("good-copy", name, "application/zip", pack)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertTrue(inbox.page("", 5).isEmpty())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            assertArrayEquals(byteArrayOf(0), drive.files.getValue("pack-1").bytes)
        }
    }

    @Test fun lostRemotePackRebuiltFromWitnessedCurrentMappingWithoutNewDescriptor(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            // The local copy was received and verified earlier, but this
            // client's descriptor queue has not yet acknowledged it.
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val inbox = java.io.File(context.filesDir,
                "drive-late-inbox/" + DriveV2Codec.hash(account.encodeToByteArray()))
            val key = DriveLateMediaCodec.name(descriptor.encode()).removePrefix(DriveLateMediaCodec.PREFIX)
            val completed = java.io.File(inbox, "completed/" + key)
            val pending = java.io.File(inbox, "pending/" + key)
            assertTrue(pending.parentFile!!.isDirectory || pending.parentFile!!.mkdirs())
            assertTrue(completed.renameTo(pending))
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            DriveSyncEngine(context, account, drive, repository).sync()
            val replacement = drive.files.filterKeys { it != "pack-1" }.values.single { it.name == name }
            assertArrayEquals(pack, replacement.bytes)
            assertArrayEquals(byteArrayOf(0), drive.files.getValue("pack-1").bytes)
            assertEquals(1, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            assertTrue(completed.isFile)
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            val count = drive.files.size
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(count, drive.files.size)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun matchingButUnprovenLocalBytesCannotRebuildRemotePack(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            SyncMediaStore(context).saveRestored(article, reference, image.mimeType, image.bytes)
            try {
                DriveSyncEngine(context, account, drive, repository).sync()
                fail("Expected unavailable verified pack")
            } catch (_: java.io.IOException) {}
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertEquals(1, drive.files.values.count { it.name == name })
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertEquals(1, DriveLateMediaInbox(java.io.File(context.filesDir, "drive-late-inbox"), account).page("", 5).size)
        }
    }

    @Test fun damagedOutgoingJournalReselectsProvenOriginAndKeepsOriginalRemotePack(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            val url = "https://example.com/article"
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-7", 7L, mapOf("primaryMarkdown" to markdown, "url" to url, "createdAt" to "1"))))
            val binding = requireNotNull(repository.acquisitionBinding(article, url, markdown))
            assertTrue(repository.persistAcquiredImage(article, url, markdown, binding,
                reference, image.mimeType, image.bytes).proven)
            val before = db.syncDao().states(account, article).toSet()
            val root = java.io.File(context.filesDir, "drive-late-outgoing")
            val journal = DriveLateMediaJournal(root, account)
            assertTrue(journal.stage(descriptor, "damaged-descriptor", pack))
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.create(descriptor.packId, name, "application/zip", pack)
            val directory = java.io.File(root, DriveV2Codec.hash(account.encodeToByteArray()))
            java.io.File(directory, "pending/pack.zip").writeBytes(byteArrayOf(0))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(1, drive.files.values.count { it.name == name })
            assertArrayEquals(pack, drive.files.getValue(descriptor.packId).bytes)
            val remote = drive.files.values.single { it.name.startsWith(DriveLateMediaCodec.PREFIX) }
            assertEquals(descriptor, DriveLateMediaCodec.decode(remote.name, remote.bytes))
            assertFalse("damaged-descriptor" in drive.files)
            assertTrue(journal.published(descriptor))
            assertNull(journal.load())
            assertEquals(1, java.io.File(directory, "quarantine").listFiles()!!.size)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun freshSnapshotAndUncoveredDeltaRestoreIndependentLateMedia(): Unit = runBlocking {
        withRepository { sourceDb, source ->
            val drive = MemoryDrive()
            seedText(drive)
            DriveSyncEngine(context, account, drive, source, snapshotInterval = 1).sync()
            val snapshot = drive.files.entries.single { it.value.name.startsWith("folio-v2-snapshot-") }
            val snapshotDoc = DriveV2Codec.decode(snapshot.value.bytes)
            assertEquals(setOf("segment-1"), DriveV2Codec.strings(snapshotDoc.getJSONArray("covered")))
            assertEquals(1, snapshotDoc.getJSONArray("ops").length())
            seedMedia(drive)
            val delta = DriveV2Codec.encode(JSONObject().put("version", 2).put("kind", "segment")
                .put("ops", DriveV2Codec.array(listOf(JSONObject().put("articleId", article)
                    .put("operationId", "title-8").put("revision", 8L)
                    .put("fields", JSONObject().put("title", "Updated title"))))))
            drive.create("delta-2", "folio-v2-segment-" + DriveV2Codec.hash(delta), "application/gzip", delta)
            val targetDb = Room.inMemoryDatabaseBuilder(context, ArticleDatabase::class.java).build()
            try {
                val targetAccount = "snapshot-target-" + account
                val target = ArticleRepository(context, targetDb.articleDao(), emptyList(), database = targetDb,
                    syncPreferences = context.getSharedPreferences(targetAccount, Context.MODE_PRIVATE))
                target.beginSync(targetAccount)
                assertNull(targetDb.articleDao().getArticle(article))
                assertNull(SyncMediaStore(context).resolveFile(article, reference))
                drive.downloaded.clear()
                DriveSyncEngine(context, targetAccount, drive, target).sync()
                val restored = requireNotNull(targetDb.articleDao().getArticle(article))
                assertEquals(markdown, restored.primaryMarkdown)
                assertEquals("Updated title", restored.title)
                assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
                assertTrue(snapshot.key in drive.downloaded && "delta-2" in drive.downloaded)
                assertTrue("descriptor-1" in drive.downloaded && "pack-1" in drive.downloaded)
                assertFalse("segment-1" in drive.downloaded)
                assertEquals(sourceDb.syncDao().states(account, article).single { it.field == "primaryMarkdown" }.revision,
                    targetDb.syncDao().states(targetAccount, article).single { it.field == "primaryMarkdown" }.revision)
                assertTrue(target.readPendingSync(targetAccount).isEmpty())
            } finally { targetDb.close() }
        }
    }

    @Test fun unavailableDescriptorDoesNotBlockTextCursorAndResumesFromDurableDiscovery(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            drive.unavailable.add("descriptor-1")
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            val inbox = DriveLateMediaInbox(java.io.File(context.filesDir, "drive-late-inbox"), account)
            suspend fun expectUnavailable() {
                try {
                    DriveSyncEngine(context, account, drive, repository).sync()
                    fail("Expected descriptor transport failure")
                } catch (e: DriveApiException) { assertEquals(404, e.statusCode) }
            }
            expectUnavailable()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertEquals(drive.files.size.toString(), prefs.getString("cursor", null))
            assertTrue(prefs.getBoolean("late_inbox_discovered", false))
            assertEquals(1, inbox.discoveryPage("", 16).size)
            val delta = DriveV2Codec.encode(JSONObject().put("version", 2).put("kind", "segment")
                .put("ops", DriveV2Codec.array(listOf(JSONObject().put("articleId", article)
                    .put("operationId", "title-8").put("revision", 8L)
                    .put("fields", JSONObject().put("title", "Text continues"))))))
            drive.create("delta-2", "folio-v2-segment-" + DriveV2Codec.hash(delta), "application/gzip", delta)
            expectUnavailable()
            assertEquals("Text continues", db.articleDao().getArticle(article)!!.title)
            assertEquals(drive.files.size.toString(), prefs.getString("cursor", null))
            assertEquals(1, inbox.discoveryPage("", 16).size)
            drive.unavailable.clear()
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(inbox.discoveryPage("", 16).isEmpty())
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertFalse("segment-1" in drive.downloaded || "delta-2" in drive.downloaded)
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun periodicRediscoveryRestoresDeletedReceiptWithoutReplayingText(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val directory = java.io.File(context.filesDir,
                "drive-late-inbox/" + DriveV2Codec.hash(account.encodeToByteArray()))
            val key = DriveLateMediaCodec.name(descriptor.encode()).removePrefix(DriveLateMediaCodec.PREFIX)
            assertTrue(java.io.File(directory, "completed/" + key).delete())
            assertTrue(java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article)).deleteRecursively())
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            prefs.edit().putLong("late_rediscovery_completed", 0L).commit()
            drive.pageSize = 2
            drive.listed.clear()
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(listOf<String?>(null), drive.listed)
            assertEquals("2", prefs.getString("late_rediscovery_page", null))
            assertNull(SyncMediaStore(context).resolveFile(article, reference))
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(listOf<String?>(null, "2"), drive.listed)
            assertNull(prefs.getString("late_rediscovery_page", null))
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertTrue("descriptor-1" in drive.downloaded && "pack-1" in drive.downloaded)
            assertFalse("segment-1" in drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(2, drive.listed.size)
            assertTrue(drive.downloaded.isEmpty())
        }
    }

    @Test fun periodicRediscoveryReconstructsDamagedDiscovery(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            drive.unavailable.add("descriptor-1")
            try {
                DriveSyncEngine(context, account, drive, repository).sync()
                fail("Expected unavailable descriptor")
            } catch (e: DriveApiException) { assertEquals(404, e.statusCode) }
            val directory = java.io.File(context.filesDir,
                "drive-late-inbox/" + DriveV2Codec.hash(account.encodeToByteArray()) + "/discovered")
            val entry = directory.listFiles()!!.single()
            entry.writeBytes(byteArrayOf(0))
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            prefs.edit().putLong("late_rediscovery_completed", 0L).commit()
            drive.unavailable.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse(entry.exists())
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertEquals(drive.files.size.toString(), prefs.getString("cursor", null))
        }
    }

    private suspend fun seedLegacyBodyPack(drive: MemoryDrive) {
        val text = DriveV2Codec.decode(segment())
        text.getJSONArray("ops").getJSONObject(0).put("packs", DriveV2Codec.array(listOf(
            JSONObject().put("id", descriptor.packId).put("hash", descriptor.packHash)
                .put("images", DriveV2Codec.array(listOf(JSONObject().put("ref", reference)
                    .put("mime", image.mimeType).put("hash", descriptor.imageHash)))))))
        val bytes = DriveV2Codec.encode(text)
        drive.create(descriptor.packId, "folio-v2-pack-" + descriptor.packHash, "application/zip", pack)
        drive.create("segment-1", "folio-v2-segment-" + DriveV2Codec.hash(bytes), "application/gzip", bytes)
    }

    @Test fun legacyBodyPackPreservesUnknownLocalMappingAndCanRetry(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedLegacyBodyPack(drive)
            val media = SyncMediaStore(context)
            val local = byteArrayOf(9, 8, 7)
            media.saveRestored(article, reference, image.mimeType, local)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(markdown, db.articleDao().getArticle(article)!!.primaryMarkdown)
            assertArrayEquals(local, requireNotNull(media.resolveFile(article, reference)).readBytes())
            val before = db.syncDao().states(account, article).toSet()
            val queue = java.io.File(context.filesDir, "drive-v2/" +
                DriveV2Codec.hash(account.encodeToByteArray()) + "/media/body-7.gz")
            assertTrue(queue.isFile)
            assertTrue(java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article)).deleteRecursively())
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertFalse(queue.exists())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun legacyBodyPackAndLateDescriptorConvergeWithoutChangingBodyStamp(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedLegacyBodyPack(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val media = SyncMediaStore(context)
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            val candidate = byteArrayOf(9, 8, 7)
            val candidatePack = DriveV2Codec.mediaPack(listOf(image.copy(bytes = candidate)))
            val remote = descriptor.copy(imageHash = DriveV2Codec.hash(candidate),
                packHash = DriveV2Codec.hash(candidatePack), packId = "late-pack")
            drive.create(remote.packId, "folio-v2-pack-" + remote.packHash, "application/zip", candidatePack)
            val raw = remote.encode()
            drive.create("late-descriptor", DriveLateMediaCodec.name(raw), "application/gzip", raw)
            DriveSyncEngine(context, account, drive, repository).sync()
            val expected = listOf(image.bytes, candidate).minByOrNull(DriveV2Codec::hash)!!
            assertArrayEquals(expected, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            assertEquals(1, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
        }
    }

    @Test fun oldPerReferenceFileIsNotShadowedByDifferentRemoteBytes(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            val legacy = java.io.File(context.filesDir, "sync-media/" + offlineImageDigest(article) + "/" + offlineImageDigest(reference))
            assertTrue(legacy.parentFile!!.mkdirs() || legacy.parentFile!!.isDirectory)
            val original = byteArrayOf(9, 8, 7)
            legacy.writeBytes(original)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(original, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertArrayEquals(original, legacy.readBytes())
            assertEquals(1, DriveLateMediaInbox(java.io.File(context.filesDir, "drive-late-inbox"), account).page("", 16).size)
        }
    }

    @Test fun cachedLegacySegmentRestoresMissingImageWithoutReplayingText(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedLegacyBodyPack(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val media = SyncMediaStore(context)
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(drive.downloaded.isEmpty())
            assertTrue(java.io.File(context.filesDir, "offline-images-v1/refs/" + offlineImageDigest(article)).deleteRecursively())
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertEquals(listOf("pack-1"), drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun cachedSnapshotRepairsCorruptLegacyImageAfterCompaction(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedLegacyBodyPack(drive)
            DriveSyncEngine(context, account, drive, repository, snapshotInterval = 1).sync()
            val cache = java.io.File(context.filesDir, "drive-v2/" +
                DriveV2Codec.hash(account.encodeToByteArray()) + "/documents")
            assertEquals("snapshot", DriveV2Codec.decode(cache.listFiles()!!.single().readBytes())
                .getJSONObject("doc").getString("kind"))
            val before = db.syncDao().states(account, article).toSet()
            val media = SyncMediaStore(context)
            requireNotNull(media.resolveFile(article, reference)).writeBytes(byteArrayOf(9, 9, 9))
            assertNull(media.resolveFile(article, reference))
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository, snapshotInterval = 1).sync()
            assertArrayEquals(image.bytes, requireNotNull(media.resolveFile(article, reference)).readBytes())
            assertEquals(listOf("pack-1"), drive.downloaded)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun proactiveAuditRebuildsLostRemotePackFromCompletedReceipt(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            drive.downloaded.clear()
            // Normal sync of healthy local bytes does not inspect the remote
            // pack again until the independent maintenance interval expires.
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(drive.downloaded.isEmpty())
            prefs.edit().putLong("late_remote_audit_completed", 0L).commit()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertArrayEquals(pack, drive.files.filterKeys { it != "pack-1" }.values.single { it.name == name }.bytes)
            assertArrayEquals(byteArrayOf(0), drive.files.getValue("pack-1").bytes)
            assertEquals(1, drive.files.values.count { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
            assertArrayEquals(image.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, reference)).readBytes())
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            val count = drive.files.size
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertEquals(count, drive.files.size)
            assertTrue(drive.downloaded.isEmpty())
        }
    }

    @Test fun proactiveAuditDoesNotUploadUnknownOrSupersededMapping(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            seedText(drive)
            seedMedia(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val name = "folio-v2-pack-" + descriptor.packHash
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            val prefs = context.getSharedPreferences("drive_v2_" + DriveV2Codec.hash(account.encodeToByteArray()), Context.MODE_PRIVATE)
            // Lose provenance without losing otherwise valid local bytes.
            val witnesses = java.io.File(context.filesDir, "drive-late-received/" + DriveV2Codec.hash(account.encodeToByteArray()))
            assertTrue(witnesses.deleteRecursively())
            assertFalse(repository.latePackRepairAllowed(account, descriptor))
            prefs.edit().putLong("late_remote_audit_completed", 0L).commit()
            drive.downloaded.clear()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(drive.downloaded.isEmpty())
            assertEquals(1, drive.files.values.count { it.name == name })
            repository.applyRemoteSync(account, listOf(com.felipeserver.nous_readitlater.data.SyncChange(
                article, "body-8", 8L, mapOf("primaryMarkdown" to markdown))))
            prefs.edit().putLong("late_remote_audit_completed", 0L).commit()
            DriveSyncEngine(context, account, drive, repository).sync()
            assertTrue(drive.downloaded.isEmpty())
            assertEquals(1, drive.files.values.count { it.name == name })
        }
    }

    private val secondImage = SyncLocalImage("https://example.com/second.png", "image/png", byteArrayOf(4, 5, 6))
    private suspend fun seedMultiImageBodyPack(drive: MemoryDrive): Pair<ByteArray, JSONObject> {
        val items = listOf(image, secondImage)
        val bytes = DriveV2Codec.mediaPack(items)
        val metadata = JSONObject().put("id", "pack-1").put("hash", DriveV2Codec.hash(bytes))
            .put("images", DriveV2Codec.array(items.map {
                JSONObject().put("ref", it.originalRef).put("mime", it.mimeType).put("hash", DriveV2Codec.hash(it.bytes))
            }))
        val text = DriveV2Codec.decode(segment())
        val op = text.getJSONArray("ops").getJSONObject(0)
        op.getJSONObject("fields").put("primaryMarkdown", markdown + "\n\n![Second](" + secondImage.originalRef + ")")
        op.put("packs", DriveV2Codec.array(listOf(metadata)))
        val raw = DriveV2Codec.encode(text)
        drive.create("pack-1", "folio-v2-pack-" + DriveV2Codec.hash(bytes), "application/zip", bytes)
        drive.create("segment-1", "folio-v2-segment-" + DriveV2Codec.hash(raw), "application/gzip", raw)
        return bytes to metadata
    }

    private fun replayInlineQueue(metadata: JSONObject): java.io.File {
        val file = java.io.File(context.filesDir, "drive-v2/" +
            DriveV2Codec.hash(account.encodeToByteArray()) + "/media/body-7.gz")
        DriveV2Codec.atomicWrite(file, DriveV2Codec.encode(JSONObject()
            .put("articleId", article).put("operationId", "body-7").put("revision", 7L)
            .put("packs", DriveV2Codec.array(listOf(metadata)))))
        return file
    }

    @Test fun multiImageBodyPackRestoresFromExactRemoteAlternative(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            val (bytes, metadata) = seedMultiImageBodyPack(drive)
            val name = "folio-v2-pack-" + metadata.getString("hash")
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            drive.create("copy-1", name, "application/zip", bytes)
            DriveSyncEngine(context, account, drive, repository).sync()
            val media = SyncMediaStore(context)
            for (item in listOf(image, secondImage)) {
                assertArrayEquals(item.bytes, requireNotNull(media.resolveFile(article, item.originalRef)).readBytes())
            }
            assertEquals(2, drive.files.values.count { it.name == name })
            assertEquals(7L, db.syncDao().states(account, article).single { it.field == "primaryMarkdown" }.revision)
            assertTrue(repository.readPendingSync(account).isEmpty())
        }
    }

    @Test fun multiImagePackReplayRebuildsOnlyFromCompleteProvenBytes(): Unit = runBlocking {
        withRepository { db, repository ->
            val drive = MemoryDrive()
            val (bytes, metadata) = seedMultiImageBodyPack(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val before = db.syncDao().states(account, article).toSet()
            val name = "folio-v2-pack-" + metadata.getString("hash")
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            val queue = replayInlineQueue(metadata)
            DriveSyncEngine(context, account, drive, repository).sync()
            assertFalse(queue.exists())
            assertArrayEquals(bytes, drive.files.filterKeys { it != "pack-1" }.values.single { it.name == name }.bytes)
            assertArrayEquals(byteArrayOf(0), drive.files.getValue("pack-1").bytes)
            assertEquals(before, db.syncDao().states(account, article).toSet())
            assertTrue(repository.readPendingSync(account).isEmpty())
            assertFalse(drive.files.values.any { it.name.startsWith(DriveLateMediaCodec.PREFIX) })
        }
    }

    @Test fun multiImagePackWithoutProofRetainsQueueAndDoesNotUpload(): Unit = runBlocking {
        withRepository { _, repository ->
            val drive = MemoryDrive()
            val (_, metadata) = seedMultiImageBodyPack(drive)
            DriveSyncEngine(context, account, drive, repository).sync()
            val name = "folio-v2-pack-" + metadata.getString("hash")
            drive.files["pack-1"] = MemoryDrive.Entry(name, byteArrayOf(0))
            val witnesses = java.io.File(context.filesDir, "drive-late-received/" + DriveV2Codec.hash(account.encodeToByteArray()))
            assertTrue(witnesses.deleteRecursively())
            val queue = replayInlineQueue(metadata)
            try {
                DriveSyncEngine(context, account, drive, repository).sync()
                fail("Expected unavailable verified pack")
            } catch (_: java.io.IOException) {}
            assertTrue(queue.isFile)
            assertEquals(1, drive.files.values.count { it.name == name })
            for (item in listOf(image, secondImage)) {
                assertArrayEquals(item.bytes, requireNotNull(SyncMediaStore(context).resolveFile(article, item.originalRef)).readBytes())
            }
        }
    }

    private class MemoryDrive : DriveSyncTransport {
        data class Entry(val name: String, val bytes: ByteArray)
        val files = linkedMapOf<String, Entry>()
        val downloaded = mutableListOf<String>()
        val unavailable = mutableSetOf<String>()
        private var next = 0
        override suspend fun generateId() = "generated-" + ++next
        override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
            if (files.containsKey(id)) throw DriveApiException(409, "exists")
            files[id] = Entry(name, bytes.copyOf())
        }
        override suspend fun get(id: String): ByteArray = synchronized(downloaded) {
            downloaded += id
            if (id in unavailable || id !in files) throw DriveApiException(404, "not found")
            files.getValue(id).bytes.copyOf()
        }
        override suspend fun startCursor() = files.size.toString()
        var pageSize = Int.MAX_VALUE
        val listed = mutableListOf<String?>()
        override suspend fun listFiles(page: String?): DriveFilePage {
            listed += page
            val start = page?.toInt() ?: 0
            val batch = files.entries.drop(start).take(pageSize).map { DriveFileRef(it.key, it.value.name) }
            val end = start + batch.size
            return DriveFilePage(batch, if (end < files.size) end.toString() else null)
        }
        override suspend fun findFile(name: String) = files.entries.firstOrNull { it.value.name == name }
            ?.let { DriveFileRef(it.key, it.value.name) }
        override suspend fun findFiles(name: String, limit: Int) = files.entries
            .filter { it.value.name == name && it.key !in unavailable }.take(limit)
            .map { DriveFileRef(it.key, it.value.name) }
        override suspend fun changes(cursor: String) = DriveChangePage(files.entries.drop(cursor.toInt()).map {
            DriveChangeRef(it.key, it.value.name, false)
        }, null, files.size.toString())
    }
}
