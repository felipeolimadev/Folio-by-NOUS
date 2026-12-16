package com.felipeserver.nous_readitlater.sync

import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class OfflineImageAcquisitionTest {
    @Test fun actualImagesNotCodeOrOrdinaryLinksAreDiscovered() {
        val markdown = """
            ![First](https://example.com/a.png)
            ![Duplicate](https://example.com/a.png)
            ![Relative](../b.png "caption")
            [Not image](https://example.com/c.png)
            `![code](https://example.com/d.png)`
            ~~~
            ![fenced](https://example.com/e.png)
            ~~~
        """.trimIndent()
        val refs = offlineImageReferences(markdown, "https://example.com/articles/page")
        assertEquals(listOf("https://example.com/a.png", "https://example.com/b.png"), refs.map { it.url.toString() })
        assertEquals("../b.png", refs.last().original)
    }

    @Test fun referenceStyleImagesAndAngleDestinations() {
        val markdown = "![Photo][hero]\n\n[hero]: <https://example.com/hero.png>"
        val refs = offlineImageReferences(markdown, "https://example.com/article")
        assertEquals(listOf("https://example.com/hero.png"), refs.map { it.url.toString() })
    }

    @Test fun rejectsUnsupportedSchemesAndCredentialUrls() {
        val markdown = "![file](file:///secret) ![data](data:image/png;base64,AAAA) ![credentials](https://user:pass@example.com/a.png)"
        assertTrue(offlineImageReferences(markdown, "https://example.com/article").isEmpty())
    }

    @Test fun budgetReservesExistingImagesEvenAfterMissingReferences() {
        val refs = offlineImageReferences("![a](a.png) ![b](b.png) ![c](c.png)",
            "https://example.com/article")
        val plan = planOfflineImages(refs, existingSize = {
            if (it.original == "c.png") 28L else null
        }, budget = 32L)
        assertEquals(4L, plan.remaining)
        assertEquals(listOf("a.png", "b.png"), plan.missing.map { it.original })
    }

    @Test fun restoredImagesOverBudgetArePreservedWithoutNewAllowance() {
        val refs = offlineImageReferences("![a](a.png) ![b](b.png) ![c](c.png)",
            "https://example.com/article")
        val plan = planOfflineImages(refs, existingSize = {
            if (it.original == "a.png") null else 20L
        }, budget = 32L)
        assertEquals(0L, plan.remaining)
        assertEquals(listOf("a.png"), plan.missing.map { it.original })
    }

    @Test fun attemptWindowRejectsNewRequestsAtMonotonicDeadline() {
        var now = 100L
        val window = OfflineImageAttemptWindow(nanoTime = { now }, budgetNanos = 10L)
        assertTrue(window.canStartImage())
        now = 109L
        assertTrue(window.canStartImage())
        now = 110L
        assertFalse(window.canStartImage())
        now = 200L
        assertFalse(window.canStartImage())
        assertTrue(OfflineImageAttemptWindow(nanoTime = { now }, budgetNanos = 10L).canStartImage())
    }

    @Test fun publicAddressPolicyRejectsLocalAndSpecialAddresses() {
        listOf("127.0.0.1", "10.0.0.1", "172.16.0.1", "192.168.0.1",
            "169.254.169.254", "100.64.0.1", "0.0.0.0", "224.0.0.1",
            "192.0.2.1", "192.88.99.1", "198.18.0.1", "198.51.100.1", "203.0.113.1",
            "::1", "fc00::1", "fe80::1", "2002:7f00:1::1").forEach {
            assertFalse(it, publicImageAddress(InetAddress.getByName(it)))
        }
        assertTrue(publicImageAddress(InetAddress.getByName("8.8.8.8")))
        assertTrue(publicImageAddress(InetAddress.getByName("2606:4700:4700::1111")))
    }
}
