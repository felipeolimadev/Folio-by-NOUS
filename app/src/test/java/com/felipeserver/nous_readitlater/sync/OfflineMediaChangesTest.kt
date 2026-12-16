package com.felipeserver.nous_readitlater.sync

import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineMediaChangesTest {
    @get:Rule val temp = TemporaryFolder()

    @Test fun committedMediaInvalidatesOnlyItsActiveArticle() = runBlocking {
        val store = OfflineImageStore(temp.newFolder())
        val versions = mutableListOf<Long>()
        val observer = launch(start = CoroutineStart.UNDISPATCHED) {
            OfflineMediaChanges.observe("a").take(2).toList(versions)
        }
        assertEquals(listOf(0L), versions)
        store.put("b", "ref", "image/png", byteArrayOf(1))
        yield()
        assertEquals(listOf(0L), versions)
        store.put("a", "ref", "image/png", byteArrayOf(2))
        withTimeout(2_000) { observer.join() }
        assertEquals(listOf(0L, 1L), versions)
        assertEquals(1L, store.resolve("a", "ref")!!.size)
    }

    @Test fun newSubscriptionInspectsDiskEvenAfterUnobservedPublication() = runBlocking {
        val store = OfflineImageStore(temp.newFolder())
        store.put("a", "ref", "image/png", byteArrayOf(3))
        assertEquals(listOf(0L), OfflineMediaChanges.observe("a").take(1).toList())
        assertEquals(1L, store.resolve("a", "ref")!!.size)
    }
}
