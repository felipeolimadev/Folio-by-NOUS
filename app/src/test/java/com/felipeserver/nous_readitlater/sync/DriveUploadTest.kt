package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DriveUploadTest {
    @Test
    fun conflictWithIdenticalBytesIsIdempotent() {
        val bytes = "same payload".encodeToByteArray()
        val transport = FakeDriveTransport(bytes, createFailure = DriveApiException(409, "exists"))

        assertEquals("reserved-id", runBlocking {
            createOrVerify(transport, "reserved-id", "blob", "application/octet-stream", bytes)
        })
        assertEquals(1, transport.createCalls)
        assertEquals(listOf("reserved-id"), transport.getCalls)
    }

    @Test
    fun conflictWithDifferentBytesPropagatesConflict() {
        val existingBytes = "old payload".encodeToByteArray()
        val attemptedBytes = "new payload".encodeToByteArray()
        val transport = FakeDriveTransport(existingBytes, createFailure = DriveApiException(409, "exists"))

        val error = assertThrows(DriveApiException::class.java) {
            runBlocking { createOrVerify(transport, "reserved-id", "blob", "application/octet-stream", attemptedBytes) }
        }
        assertEquals(409, error.statusCode)
        assertEquals(listOf("reserved-id"), transport.getCalls)
    }

    @Test
    fun nonConflictCreateFailureIsNotReadOrSwallowed() {
        val bytes = byteArrayOf(1, 2, 3)
        val transport = FakeDriveTransport(byteArrayOf(), createFailure = DriveApiException(503, "unavailable"))

        val error = assertThrows(DriveApiException::class.java) {
            runBlocking { createOrVerify(transport, "reserved-id", "blob", "application/octet-stream", bytes) }
        }
        assertEquals(503, error.statusCode)
        assertTrue(transport.getCalls.isEmpty())
    }
}

private class FakeDriveTransport(
    private val existingBytes: ByteArray,
    private val createFailure: DriveApiException,
) : DriveSyncTransport {
    var createCalls = 0
    val getCalls = mutableListOf<String>()

    override suspend fun generateId() = error("not used")
    override suspend fun create(id: String, name: String, mime: String, bytes: ByteArray) {
        createCalls++
        throw createFailure
    }
    override suspend fun get(id: String): ByteArray {
        getCalls += id
        return existingBytes
    }
    override suspend fun startCursor() = error("not used")
    override suspend fun listFiles(page: String?) = error("not used")
    override suspend fun findFile(name: String) = error("not used")
    override suspend fun changes(cursor: String) = error("not used")
}
