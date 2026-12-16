package com.felipeserver.nous_readitlater.sync

import org.junit.Assert.*
import org.junit.Test

class OfflineMediaReferenceAuditTest {
    @Test fun primaryAndAlternateReferencesAreRetainedWithoutCodeExamples() {
        val bodies = listOf("![a](a.png) ![b][hero] ![local](file:///example.png)\n\n[hero]: <https://example.com/b.png>",
            "![old](old.png)\n\n~~~\n![code](code.png)\n~~~")
        assertEquals(setOf("a.png", "https://example.com/b.png", "file:///example.png", "old.png"),
            retainedImageReferences(bodies))
    }

    @Test fun emptyBodiesAllowPruningButAmbiguousOrOversizedBodiesDoNot() {
        assertEquals(emptySet<String>(), retainedImageReferences(listOf("Text only")))
        assertNull(retainedImageReferences(listOf("x".repeat(500_001))))
        assertNull(retainedImageReferences(listOf("![image][undefined]")))
    }
}
