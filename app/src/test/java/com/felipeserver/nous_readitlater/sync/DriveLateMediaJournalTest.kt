package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class DriveLateMediaJournalTest {
    @get:Rule val temp = TemporaryFolder()
    private val image = SyncLocalImage("https://example.com/image.png", "image/png", byteArrayOf(1, 2, 3))
    private val pack = DriveV2Codec.mediaPack(listOf(image))
    private val descriptor = DriveLateImage(DriveBodyStamp("article-a", 7L, "body-7"),
        image.originalRef, image.mimeType, DriveV2Codec.hash(image.bytes), DriveV2Codec.hash(pack), "pack-1")

    @Test fun interruptedRemoteCreateResumesExactIdsAndBytesAfterRestart() = runBlocking {
        val root = temp.newFolder()
        val drive = JournalDrive()
        val journal = DriveLateMediaJournal(root, "account-a")
        assertTrue(journal.stage(descriptor, "descriptor-1", pack))
        drive.failAfterDescriptor = true
        try {
            journal.publish(drive) { LateMediaAssociation.CURRENT }
            fail("Expected simulated interruption")
        } catch (_: IOException) {}
        assertEquals(listOf("pack-1", "descriptor-1"), drive.files.keys.toList())
        val reopened = DriveLateMediaJournal(root, "account-a")
        assertFalse(reopened.published(descriptor))
        assertEquals(descriptor, reopened.load()!!.descriptor)
        assertEquals(LateMediaPublish.PUBLISHED, reopened.publish(drive) { LateMediaAssociation.CURRENT })
        assertEquals(2, drive.files.size)
        assertEquals(listOf("pack-1", "descriptor-1"), drive.verified)
        assertTrue(reopened.published(descriptor))
        assertNull(reopened.load())
        assertFalse(reopened.stage(descriptor.copy(packId = "another-pack"), "another-descriptor", pack))
    }

    @Test fun bodyChangeBetweenPackAndDescriptorPreventsAttachmentPublication() = runBlocking {
        val drive = JournalDrive()
        val journal = DriveLateMediaJournal(temp.newFolder(), "account-a")
        journal.stage(descriptor, "descriptor-1", pack)
        val result = journal.publish(drive) {
            if (drive.files.isEmpty()) LateMediaAssociation.CURRENT else LateMediaAssociation.SUPERSEDED
        }
        assertEquals(LateMediaPublish.SUPERSEDED, result)
        assertEquals(setOf("pack-1"), drive.files.keys)
        assertFalse(journal.published(descriptor))
        assertNull(journal.load())
    }

    @Test fun futureOrInactiveAccountDefersAndAccountsNeverShareReceipts() = runBlocking {
        val root = temp.newFolder()
        val drive = JournalDrive()
        val first = DriveLateMediaJournal(root, "account-a")
        val other = DriveLateMediaJournal(root, "account-b")
        first.stage(descriptor, "descriptor-1", pack)
        assertEquals(LateMediaPublish.DEFERRED, first.publish(drive) { LateMediaAssociation.WAIT_FOR_BODY })
        assertEquals(LateMediaPublish.DEFERRED, first.publish(drive) { LateMediaAssociation.INACTIVE_ACCOUNT })
        assertTrue(drive.files.isEmpty())
        assertNotNull(first.load())
        assertNull(other.load())
        assertEquals(LateMediaPublish.PUBLISHED, first.publish(drive) { LateMediaAssociation.CURRENT })
        assertFalse(other.published(descriptor))
    }

    @Test fun missingReusedPackRetiresJournalWithoutReceiptOrDescriptor(): Unit = runBlocking {
        val root = temp.newFolder()
        val journal = DriveLateMediaJournal(root, "account-a")
        val drive = JournalDrive()
        journal.stage(descriptor, "descriptor-1", pack, reusePack = true)
        val reopened = DriveLateMediaJournal(root, "account-a")
        assertTrue(reopened.load()!!.reusePack)
        assertEquals(LateMediaPublish.RESELECT, reopened.publish(drive,
            verifyExistingPack = { _, _ -> false }) { LateMediaAssociation.CURRENT })
        assertFalse(reopened.published(descriptor))
        assertNull(reopened.load())
        assertTrue(drive.files.isEmpty())
    }

    @Test fun corruptedPendingPackIsQuarantinedWithoutUploadOrReceipt(): Unit = runBlocking {
        val root = temp.newFolder()
        val journal = DriveLateMediaJournal(root, "account-a")
        val drive = JournalDrive()
        journal.stage(descriptor, "descriptor-1", pack)
        val directory = java.io.File(root, DriveV2Codec.hash("account-a".encodeToByteArray()))
        java.io.File(directory, "pending/pack.zip").writeBytes(byteArrayOf(0))
        assertEquals(LateMediaPublish.RESELECT, journal.publish(drive) { error("damaged entry must not authorize upload") })
        assertNull(journal.load())
        assertFalse(journal.published(descriptor))
        assertTrue(drive.files.isEmpty())
        val preserved = java.io.File(directory, "quarantine").listFiles()!!.single()
        assertArrayEquals(byteArrayOf(0), java.io.File(preserved, "pack.zip").readBytes())
        assertArrayEquals(descriptor.encode(), java.io.File(preserved, "descriptor.gz").readBytes())
        assertTrue(journal.stage(descriptor, "descriptor-2", pack))
        assertEquals(LateMediaPublish.PUBLISHED, journal.publish(drive) { LateMediaAssociation.CURRENT })
        assertEquals(setOf("pack-1", "descriptor-2"), drive.files.keys)
        assertTrue(journal.published(descriptor))
    }

    @Test fun malformedManifestCannotReuseUntrustedReservedIds(): Unit = runBlocking {
        val root = temp.newFolder()
        val journal = DriveLateMediaJournal(root, "account-a")
        val drive = JournalDrive()
        journal.stage(descriptor, "descriptor-1", pack)
        val directory = java.io.File(root, DriveV2Codec.hash("account-a".encodeToByteArray()))
        java.io.File(directory, "pending/manifest.json").writeText("{")
        assertEquals(LateMediaPublish.RESELECT, journal.publish(drive) { error("damaged manifest must not authorize upload") })
        assertTrue(drive.files.isEmpty())
        assertFalse(journal.published(descriptor))
        assertNull(journal.load())
        assertEquals("{", java.io.File(java.io.File(directory, "quarantine").listFiles()!!.single(), "manifest.json").readText())
    }

    private class JournalDrive : DriveSyncTransport {
        val files = linkedMapOf<String, ByteArray>()
        val verified = mutableListOf<String>()
        var failAfterDescriptor = false

        override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
            if (id in files) throw DriveApiException(409, "exists")
            files[id] = bytes.copyOf()
            if (failAfterDescriptor && name.startsWith(DriveLateMediaCodec.PREFIX)) {
                failAfterDescriptor = false
                throw IOException("Connection interrupted after remote create")
            }
        }
        override suspend fun get(id: String): ByteArray {
            verified += id
            return files.getValue(id).copyOf()
        }
        override suspend fun generateId() = error("reserved before staging")
        override suspend fun startCursor() = error("not used")
        override suspend fun listFiles(page: String?) = error("not used")
        override suspend fun findFile(name: String) = error("not used")
        override suspend fun changes(cursor: String) = error("not used")
    }
}
