package com.felipeserver.nous_readitlater.sync

/** Creates a file once; a conflict is accepted only when the reserved ID already holds identical bytes. */
internal suspend fun createOrVerify(
    drive: DriveSyncTransport,
    id: String,
    name: String,
    mime: String,
    bytes: ByteArray,
): String {
    try {
        drive.create(id, name, mime, bytes)
    } catch (failure: DriveApiException) {
        if (failure.statusCode != 409 || !drive.get(id).contentEquals(bytes)) throw failure
    }
    return id
}
