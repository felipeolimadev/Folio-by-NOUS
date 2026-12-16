package com.felipeserver.nous_readitlater.data

import org.junit.Assert.*
import org.junit.Test

class CaptureLinkIdentityTest {
    @Test fun equivalentTransportSpellingsShareIdentity() {
        assertEquals(captureLinkIdentity("HTTPS://Example.TEST:443?q=1#section"),
            captureLinkIdentity("https://example.test/?q=1#section"))
        assertEquals(captureLinkIdentity("http://EXAMPLE.test:80/"), captureLinkIdentity("http://example.test"))
        assertEquals(captureLinkIdentity("https://[2001:DB8::1]:443/"), captureLinkIdentity("https://[2001:db8::1]/"))
    }

    @Test fun significantUrlComponentsAreNotDiscardedOrReordered() {
        val baseline = captureLinkIdentity("https://example.test/a?q=1&utm_source=x#view")
        assertNotNull(baseline)
        for (other in listOf(
            "https://example.test/a?q=2&utm_source=x#view",
            "https://example.test/a?q=1#view",
            "https://example.test/a?utm_source=x&q=1#view",
            "https://example.test/a?q=1&utm_source=x#other",
            "https://example.test/A?q=1&utm_source=x#view",
            "https://example.test/a/?q=1&utm_source=x#view",
            "https://example.test:444/a?q=1&utm_source=x#view",
            "http://example.test/a?q=1&utm_source=x#view",
            "https://example.test.evil/a?q=1&utm_source=x#view",
        )) assertNotEquals(other, baseline, captureLinkIdentity(other))
        assertNotEquals(captureLinkIdentity("https://example.test/a%2Fb"), captureLinkIdentity("https://example.test/a/b"))
        assertNotEquals(captureLinkIdentity("https://example.test/a?"), captureLinkIdentity("https://example.test/a"))
        assertNotEquals(captureLinkIdentity("https://example.test/a#"), captureLinkIdentity("https://example.test/a"))
    }

    @Test fun malformedOrCredentialBearingUrlsHaveNoIdentity() {
        for (url in listOf("file:///a", "https://user:pass@example.test/a", "https://example.test:99999/", "not a url")) {
            assertNull(url, captureLinkIdentity(url))
        }
    }

    @Test fun sharedAndManualUrlsKeepSignificantRawPathsAndTrailingPunctuation() {
        val links = listOf(
            "https://example.test/a//b/../c?q=1&signature=x%2Fy!",
            "https://example.test/a/./b?filter=(x)",
            "https://example.test/a?value=one;",
            "https://example.test/a#chapter.",
            "https://example.test/a%2Fb?order=1&order=2",
            "https://[2001:db8::1]",
            "https://example.test/a?q="
        )
        for (url in links) {
            assertEquals(url, SharedInputParser.validatedHttpUrl(url))
            assertEquals(url, SharedInputParser.parse(url)?.url)
        }
        assertEquals(links, parseCaptureLinks(links.joinToString("\n")).urls)
        assertNotEquals(captureLinkIdentity(links[0]),
            captureLinkIdentity("https://example.test/a/c?q=1&signature=x%2Fy!"))
    }

    @Test fun embeddedValidTokenIsPreservedAndInvalidClosingDelimiterCanBeRecovered() {
        val signed = "https://example.test/a?sig=abc!"
        assertEquals(signed, SharedInputParser.parse("Leia: " + signed)?.url)
        assertEquals("https://example.test/a", SharedInputParser.parse("Leia [https://example.test/a]")?.url)
        assertEquals("https://example.test/caf%C3%A9?q=ol%C3%A1",
            SharedInputParser.validatedHttpUrl("https://example.test/café?q=olá"))
    }

    @Test fun invalidPortsAreRejectedByBothValidationAndIdentity() {
        for (url in listOf("https://example.test:0/a", "https://example.test:65536/a",
            "https://user:pass@example.test/a")) {
            assertNull(SharedInputParser.validatedHttpUrl(url))
            assertNull(captureLinkIdentity(url))
            assertNotNull(parseCaptureLinks(url).error)
        }
    }

}
