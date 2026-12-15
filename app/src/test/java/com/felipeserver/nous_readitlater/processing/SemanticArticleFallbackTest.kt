package com.felipeserver.nous_readitlater.processing

import com.felipeserver.nous_readitlater.data.ProcessingOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class SemanticArticleFallbackTest {
    private val url = "https://example.com/article"
    private val paragraph = "An article with enough meaningful content to test the semantic fallback without relying on an external page or any hidden data. It is intentionally readable."
    private val html = "<html><head><title>Fixture &amp; reading</title></head><body><nav>NavigationNoise</nav><article><p>$paragraph</p><p hidden>HiddenNoise</p><div style='display:none'>InvisibleNoise</div><pre>val example = 42</pre><table><tr><td>Metric<td>42</table><script>ScriptNoise</script></article><footer>FooterNoise</footer></body></html>"

    @Test fun scopesOnlyExplicitArticleAndPreservesStructure() {
        val scoped = requireNotNull(SemanticArticleFallback.scopedHtml(html, url))
        assertTrue(scoped.contains(paragraph))
        assertTrue(scoped.contains("<table"))
        assertTrue(scoped.contains("<pre"))
        assertTrue(scoped.contains("Fixture &amp; reading"))
        listOf("NavigationNoise", "HiddenNoise", "InvisibleNoise", "ScriptNoise", "FooterNoise").forEach { assertFalse(scoped.contains(it)) }
    }

    @Test fun rejectsAmbiguousOrRestrictedDocuments() {
        listOf(
            "<article><p>$paragraph</p></article><article><p>$paragraph</p></article>",
            "<div><p>$paragraph</p></div>",
            "<article><p>$paragraph</p><div class='paywall'>Subscribe</div></article>",
            "<article><p>$paragraph</p><input type='password'></article>",
            "<article><p>$paragraph</p><script type='application/ld+json'>{\"isAccessibleForFree\":false}</script></article>",
            "<article hidden><p>$paragraph</p></article>",
            "<article><p>Enable JavaScript</p></article>",
        ).forEach { assertNull(SemanticArticleFallback.scopedHtml(it, url)) }
    }

    @Test fun successfulPrimaryIsNeverReplacedEvenWhenShort() = runBlocking {
        var calls = 0
        val output = extractWithSemanticFallback(html, url) { _, _ -> calls++; ProcessingOutput("Short article") }
        assertEquals(1, calls)
        assertEquals("Short article", output.markdown)
        assertTrue(output.warnings.isEmpty())
    }

    @Test fun failedPrimaryRetriesExactlyOnceWithVisibleSemanticContent() = runBlocking {
        var calls = 0
        val output = extractWithSemanticFallback(html, url) { input, _ ->
            calls++
            if (calls == 1) throw IllegalStateException("primary failed")
            assertFalse(input.contains("HiddenNoise"))
            ProcessingOutput("Recovered content")
        }
        assertEquals(2, calls)
        assertEquals("Recovered content", output.markdown)
        assertEquals(1, output.warnings.size)
    }

    @Test fun fallbackRetryUsesRealKleadAndPreservesReadableArticle() = runBlocking {
        var calls = 0
        val processor = KleadProcessor()
        val output = extractWithSemanticFallback(html, url) { input, source ->
            calls++
            if (calls == 1) throw IllegalStateException("Injected initial extraction failure")
            processor.process(input, source)
        }
        assertEquals(2, calls)
        assertTrue(output.markdown.contains("enough meaningful content"))
        assertFalse(output.markdown.contains("HiddenNoise"))
        assertFalse(output.markdown.contains("InvisibleNoise"))
        assertFalse(output.markdown.contains("NavigationNoise"))
        assertTrue(output.warnings.any { it.contains("semântico estático") })
    }

    @Test fun cancellationIsNeverConvertedIntoFallback() = runBlocking {
        var calls = 0
        try {
            extractWithSemanticFallback(html, url) { _, _ -> calls++; throw CancellationException("cancelled") }
            fail("Cancellation must propagate")
        } catch (_: CancellationException) {
            assertEquals(1, calls)
        }
    }

    @Test fun restrictedPageDoesNotRetry() = runBlocking {
        var calls = 0
        try {
            extractWithSemanticFallback("<article class='paywall'><p>$paragraph</p></article>", url) { _, _ ->
                calls++; ProcessingOutput("")
            }
            fail("Restricted page must not be recovered")
        } catch (_: IllegalArgumentException) {
            assertEquals(1, calls)
        }
    }
}
