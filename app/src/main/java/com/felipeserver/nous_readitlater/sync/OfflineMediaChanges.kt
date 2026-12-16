package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** Process-local invalidation, not persistence. Only active observers
 * occupy entries; a new subscriber always inspects the current disk state.
 * Register before the initial emission to close the read/subscribe race. */
internal object OfflineMediaChanges {
    private class Subscription {
        val version = MutableStateFlow(0L)
        var readers = 0
    }
    private val subscriptions = mutableMapOf<String, Subscription>()

    fun observe(articleId: String): Flow<Long> = flow {
        val entry = synchronized(subscriptions) {
            subscriptions.getOrPut(articleId) { Subscription() }.also { it.readers++ }
        }
        try {
            emitAll(entry.version)
        } finally {
            synchronized(subscriptions) {
                if (--entry.readers == 0) subscriptions.remove(articleId)
            }
        }
    }

    fun published(articleId: String) {
        synchronized(subscriptions) {
            subscriptions[articleId]?.let { it.version.value++ }
        }
    }
}
