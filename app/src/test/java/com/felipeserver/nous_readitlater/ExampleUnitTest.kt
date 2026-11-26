package com.felipeserver.nous_readitlater

import org.junit.Test

import org.junit.Assert.*
import com.felipeserver.nous_readitlater.data.SharedInputParser
import com.felipeserver.nous_readitlater.data.SourceKind

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun sharedHttpLinkIsClassifiedAsLink() {
        val input = SharedInputParser.parse("Leia este artigo: https://example.com/reader?x=1")

        assertNotNull(input)
        assertEquals(SourceKind.LINK, input?.kind)
        assertEquals("https://example.com/reader?x=1", input?.url)
    }

    @Test
    fun ordinarySharedTextDoesNotEnterArticlePipelines() {
        val input = SharedInputParser.parse("Anotações para ler depois")

        assertNotNull(input)
        assertEquals(SourceKind.TEXT, input?.kind)
        assertNull(input?.url)
    }

    @Test
    fun nonHttpUriIsKeptAsText() {
        val input = SharedInputParser.parse("javascript:alert(1)")

        assertNotNull(input)
        assertEquals(SourceKind.TEXT, input?.kind)
        assertNull(input?.url)
    }
}
