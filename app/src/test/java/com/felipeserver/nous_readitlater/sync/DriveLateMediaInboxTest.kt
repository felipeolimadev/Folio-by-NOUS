package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.IOException

class DriveLateMediaInboxTest {
    @get:Rule val temp = TemporaryFolder()
    private val image = SyncLocalImage("https://example.com/image.png", "image/png", byteArrayOf(1, 2, 3))
    private val pack = DriveV2Codec.mediaPack(listOf(image))
    private val descriptor = DriveLateImage(DriveBodyStamp("article-a", 7L, "body-7"),
        image.originalRef, image.mimeType, DriveV2Codec.hash(image.bytes), DriveV2Codec.hash(pack), "pack-1")
    private val raw = descriptor.encode()
    private val name = DriveLateMediaCodec.name(raw)
    private val key = name.removePrefix(DriveLateMediaCodec.PREFIX)

    @Test fun futureBodySurvivesRestartAndReplayDoesNotDuplicateReceipt(): Unit = runBlocking {
        val root = temp.newFolder()
        val first = DriveLateMediaInbox(root, "account-a")
        assertTrue(first.enqueue(name, raw))
        assertFalse(first.enqueue(name, raw))
        assertEquals(listOf(key), first.page("", 5))
        assertTrue(first.page(key, 5).isEmpty())
        assertEquals(LateMediaReceive.DEFERRED, first.process(key, { LateMediaAssociation.WAIT_FOR_BODY },
            { error("must not fetch") }, { _, _ -> error("must not restore") }))
        val reopened = DriveLateMediaInbox(root, "account-a")
        var restores = 0
        assertEquals(LateMediaReceive.RESTORED, reopened.process(key, { LateMediaAssociation.CURRENT },
            { assertEquals("pack-1", it.packId); pack }, { d, bytes ->
                assertEquals(descriptor, d)
                assertArrayEquals(image.bytes, bytes)
                restores++
                LateMediaRestore.STORED
            }))
        assertEquals(1, restores)
        assertTrue(reopened.page("", 5).isEmpty())
        assertFalse(DriveLateMediaInbox(root, "account-a").enqueue(name, raw))
        assertTrue(DriveLateMediaInbox(root, "account-b").enqueue(name, raw))
    }

    @Test fun interruptionAndLocalConflictPreservePendingUntilRevalidated(): Unit = runBlocking {
        val root = temp.newFolder()
        val inbox = DriveLateMediaInbox(root, "account-a")
        inbox.enqueue(name, raw)
        try {
            inbox.process(key, { LateMediaAssociation.CURRENT }, { throw IOException("interrupted") },
                { _, _ -> error("must not restore") })
            fail("Expected interruption")
        } catch (_: IOException) {}
        val reopened = DriveLateMediaInbox(root, "account-a")
        assertEquals(listOf(key), reopened.page("", 5))
        assertEquals(LateMediaReceive.CONFLICT, reopened.process(key, { LateMediaAssociation.CURRENT },
            { pack }, { _, _ -> LateMediaRestore.LOCAL_CONFLICT }))
        assertEquals(listOf(key), reopened.page("", 5))
        assertEquals(LateMediaReceive.SUPERSEDED, reopened.process(key, { LateMediaAssociation.SUPERSEDED },
            { error("must not fetch") }, { _, _ -> error("must not restore") }))
        assertTrue(reopened.page("", 5).isEmpty())
    }

    @Test fun revisionOrAccountChangeDuringDownloadCannotCompleteIncorrectRestore(): Unit = runBlocking {
        val inbox = DriveLateMediaInbox(temp.newFolder(), "account-a")
        inbox.enqueue(name, raw)
        assertEquals(LateMediaReceive.DEFERRED, inbox.process(key, { LateMediaAssociation.CURRENT },
            { pack }, { _, _ -> LateMediaRestore.INACTIVE_ACCOUNT }))
        assertEquals(listOf(key), inbox.page("", 5))
        assertEquals(LateMediaReceive.SUPERSEDED, inbox.process(key, { LateMediaAssociation.CURRENT },
            { pack }, { _, _ -> LateMediaRestore.SUPERSEDED }))
        assertTrue(inbox.page("", 5).isEmpty())
    }

    @Test fun checksumAndMultiImagePackRejectionNeverMarkCompleted(): Unit = runBlocking {
        val inbox = DriveLateMediaInbox(temp.newFolder(), "account-a")
        inbox.enqueue(name, raw)
        try {
            inbox.process(key, { LateMediaAssociation.CURRENT }, { byteArrayOf(0) },
                { _, _ -> error("must not restore") })
            fail("Expected invalid checksum")
        } catch (_: IllegalArgumentException) {}
        assertEquals(listOf(key), inbox.page("", 5))
        val multiple = DriveV2Codec.mediaPack(listOf(image, image.copy(bytes = byteArrayOf(9))))
        assertThrows(IllegalArgumentException::class.java) {
            DriveLateMediaCodec.verifiedBytes(descriptor.copy(packHash = DriveV2Codec.hash(multiple)), multiple)
        }
        assertThrows(IllegalArgumentException::class.java) {
            inbox.enqueue(name, byteArrayOf(0))
        }
    }

    @Test fun corruptRecordRejectsIncorrectReplacementAndRetainsRecoveryKey(): Unit = runBlocking {
        val root = temp.newFolder()
        val inbox = DriveLateMediaInbox(root, "account-a")
        inbox.enqueue(name, raw)
        val pending = java.io.File(root, DriveV2Codec.hash("account-a".encodeToByteArray()) + "/pending/" + key)
        pending.writeBytes(byteArrayOf(0))
        try {
            inbox.repairRecord(key, false) { byteArrayOf(1) }
            fail("Expected invalid replacement")
        } catch (_: IllegalArgumentException) {}
        assertArrayEquals(byteArrayOf(0), pending.readBytes())
        assertEquals(listOf(key), inbox.page("", 5))
        assertTrue(inbox.repairRecord(key, false) { requested ->
            assertEquals(name, requested)
            raw
        })
        assertArrayEquals(raw, pending.readBytes())
        assertFalse(inbox.repairRecord(key, false) { error("healthy record must not download") })
    }


    @Test fun discoverySurvivesRestartUntilValidatedDescriptorOrRejectionIsDurable(): Unit = runBlocking {
        val root = temp.newFolder()
        val inbox = DriveLateMediaInbox(root, "account-a")
        inbox.discover(name, "descriptor-1")
        inbox.discover(name, "descriptor-1")
        val discovered = inbox.discoveryPage("", 16).single()
        val reopened = DriveLateMediaInbox(root, "account-a")
        try {
            reopened.fetchDiscovered(discovered) { throw IOException("transport unavailable") }
            fail("Expected transport failure")
        } catch (_: IOException) {}
        assertEquals(listOf(discovered), reopened.discoveryPage("", 16))
        assertTrue(reopened.page("", 16).isEmpty())
        reopened.fetchDiscovered(discovered) { id -> assertEquals("descriptor-1", id); raw }
        assertTrue(reopened.discoveryPage("", 16).isEmpty())
        assertEquals(listOf(key), reopened.page("", 16))
        reopened.discover(name, "descriptor-1")
        assertTrue(reopened.discoveryPage("", 16).isEmpty())
        val invalid = DriveLateMediaCodec.PREFIX + "0".repeat(64)
        reopened.discover(invalid, "invalid-1")
        reopened.fetchDiscovered(reopened.discoveryPage("", 16).single()) { byteArrayOf(0) }
        assertTrue(reopened.known(invalid, "invalid-1"))
        assertTrue(reopened.discoveryPage("", 16).isEmpty())
        assertTrue(DriveLateMediaInbox(root, "account-b").page("", 16).isEmpty())
    }

}
