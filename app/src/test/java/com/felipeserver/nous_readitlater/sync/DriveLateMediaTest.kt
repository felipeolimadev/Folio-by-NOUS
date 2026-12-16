package com.felipeserver.nous_readitlater.sync

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DriveLateMediaTest {
    private val stamp = DriveBodyStamp("article-a", 7L, "body-operation")
    private val ref = "https://example.com/image.png"
    private val image = SyncLocalImage(ref, "image/png", byteArrayOf(1, 2, 3))
    private val pack = DriveV2Codec.mediaPack(listOf(image))
    private val descriptor = DriveLateImage(stamp, ref, image.mimeType, DriveV2Codec.hash(image.bytes),
        DriveV2Codec.hash(pack), "pack-id")

    @Test fun independentDescriptorRoundTripsWithoutTextFields() {
        val bytes = descriptor.encode()
        val name = DriveLateMediaCodec.name(bytes)
        assertEquals(descriptor, DriveLateMediaCodec.decode(name, bytes))
        assertArrayEquals(image.bytes, DriveLateMediaCodec.verifiedBytes(descriptor, pack))
        assertFalse(name.startsWith("folio-v2-segment-"))
        assertFalse(name.startsWith("folio-v2-snapshot-"))
        assertFalse(name.startsWith("folio-v2-pack-"))
        val json = DriveV2Codec.decode(bytes)
        assertFalse(json.has("fields"))
        assertFalse(json.has("ops"))
        assertEquals(7L, json.getLong("bodyRevision"))
    }

    @Test fun identityIsStableAcrossPackIdsAndNotAcrossBodyRevisions() {
        assertEquals(descriptor.identity(), descriptor.copy(packId = "other-pack").identity())
        assertNotEquals(descriptor.identity(), descriptor.copy(body = stamp.copy(revision = 8)).identity())
        assertNotEquals(descriptor.identity(), descriptor.copy(reference = "other.png").identity())
        assertNotEquals(descriptor.identity(), descriptor.copy(imageHash = "0".repeat(64)).identity())
    }

    @Test fun staleBodyTombstoneAndUnknownReferenceNeverMatch() {
        assertTrue(descriptor.accepts(stamp, setOf(ref), false))
        assertFalse(descriptor.accepts(stamp.copy(operationId = "concurrent-edit"), setOf(ref), false))
        assertFalse(descriptor.accepts(stamp.copy(revision = 8), setOf(ref), false))
        assertFalse(descriptor.accepts(stamp, setOf(ref), true))
        assertFalse(descriptor.accepts(null, setOf(ref), false))
        assertFalse(descriptor.accepts(stamp, emptySet(), false))
        assertFalse(descriptor.accepts(stamp, null, false))
    }

    @Test fun checksumMismatchAndUnexpectedTextOperationsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            DriveLateMediaCodec.decode(DriveLateMediaCodec.name(byteArrayOf(0)), descriptor.encode())
        }
        assertThrows(IllegalArgumentException::class.java) {
            DriveLateMediaCodec.verifiedBytes(descriptor, byteArrayOf(0))
        }
        val forged = DriveV2Codec.decode(descriptor.encode()).put("fields", JSONObject().put("primaryMarkdown", "changed"))
        val bytes = DriveV2Codec.encode(forged)
        assertThrows(IllegalArgumentException::class.java) {
            DriveLateMediaCodec.decode(DriveLateMediaCodec.name(bytes), bytes)
        }
    }
}
