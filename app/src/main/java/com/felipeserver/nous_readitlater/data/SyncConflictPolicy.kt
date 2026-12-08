package com.felipeserver.nous_readitlater.data

/** A persisted field winner. Values are decoded JSON scalars. */
internal data class SyncFieldStamp(
    val revision: Long,
    val operationId: String,
    val value: String?,
)

/** Per-field logical ordering with a durable tombstone that cannot be undone by later fields. */
internal fun syncFieldWins(
    field: String,
    incoming: SyncFieldStamp,
    current: Map<String, SyncFieldStamp>,
): Boolean {
    val tombstoned = current["deleted"]?.value == "true"
    if (field == "deleted" && incoming.value == "true") {
        val previous = current["deleted"]?.takeIf { it.value == "true" } ?: return true
        return isAtLeast(incoming, previous)
    }
    if (tombstoned) return false
    val previous = current[field] ?: return true
    return isAtLeast(incoming, previous)
}

private fun isAtLeast(incoming: SyncFieldStamp, current: SyncFieldStamp): Boolean =
    incoming.revision > current.revision ||
        (incoming.revision == current.revision && incoming.operationId >= current.operationId)
