package com.felipeserver.nous_readitlater.sync

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class DriveV2CodecTest {
    private fun op(article: String, id: String, rev: Long, vararg fields: Pair<String, String?>) =
        JSONObject().put("articleId", article).put("operationId", id).put("revision", rev)
            .put("fields", JSONObject().apply { fields.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) } })

    @Test fun compressedSegmentsRoundTripUnicodeAndNull() {
        val original = JSONObject().put("version", 2).put("kind", "segment").put("ops",
            DriveV2Codec.array(listOf(op("article", "id", 1, "primaryMarkdown" to "Olá 🌎\n# Título", "archivedAt" to null))))
        val compressed = DriveV2Codec.encode(original)
        assertEquals(original.toString(), DriveV2Codec.decode(compressed).toString())
    }

    @Test fun compactionKeepsPerFieldStampAndNull() {
        val a = op("a", "x", 1, "title" to "First", "readProgress" to "0.1")
        val b = op("a", "y", 2, "readProgress" to "0.8", "archivedAt" to null)
        val result = DriveV2Codec.compact(listOf(b, a))
        assertEquals(2, result.size)
        val title = result.single { it.getJSONObject("fields").has("title") }
        val progress = result.single { it.getJSONObject("fields").has("readProgress") }
        assertEquals(1L, title.getLong("revision"))
        assertEquals(2L, progress.getLong("revision"))
        assertFalse(title.getJSONObject("fields").has("readProgress"))
        assertTrue(progress.getJSONObject("fields").isNull("archivedAt"))
    }

    @Test fun tombstonesWinEvenOverLaterWrites() {
        val result = DriveV2Codec.compact(listOf(op("a", "b", 8, "title" to "Old"),
            op("a", "d", 2, "deleted" to "true"), op("a", "z", 100, "title" to "Resurrect")))
        assertEquals(1, result.size)
        assertEquals("true", result.single().getJSONObject("fields").getString("deleted"))
    }

    @Test fun mediaPackDeduplicatesAndChecksBytes() {
        val bytes = byteArrayOf(1, 2, 3, 4)
        val images = listOf(SyncLocalImage("a", "image/png", bytes), SyncLocalImage("b", "image/png", bytes))
        val pack = DriveV2Codec.mediaPack(images)
        val decoded = DriveV2Codec.unpack(pack)
        assertEquals(1, decoded.size)
        assertArrayEquals(bytes, decoded[DriveV2Codec.hash(bytes)])
        assertArrayEquals(pack, DriveV2Codec.mediaPack(images.reversed()))
    }

    @Test(expected = IllegalArgumentException::class)
    fun boundedReadRejectsOversize() {
        DriveV2Codec.readBounded(ByteArray(6).inputStream(), 5)
    }
}
