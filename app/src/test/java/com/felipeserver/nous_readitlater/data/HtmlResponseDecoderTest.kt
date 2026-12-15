package com.felipeserver.nous_readitlater.data

import java.nio.charset.Charset
import org.junit.Assert.*
import org.junit.Test

class HtmlResponseDecoderTest {
    private val latin = Charset.forName("windows-1252")
    private val text = "Ciência, atenção e € — conhecimento"

    @Test fun bomTakesPrecedenceAndIsRemoved() {
        val utf8 = byteArrayOf(0xef.toByte(), 0xbb.toByte(), 0xbf.toByte()) + text.toByteArray()
        assertEquals(text, HtmlResponseDecoder.decode(utf8, "text/html; charset=iso-8859-1"))
        val utf16 = byteArrayOf(0xff.toByte(), 0xfe.toByte()) + text.toByteArray(Charsets.UTF_16LE)
        assertEquals(text, HtmlResponseDecoder.decode(utf16, "text/html"))
    }

    @Test fun transportTakesPrecedenceAndHandlesQuotedLegacyLabels() {
        val html = "<meta charset='utf-8'><p>$text</p>"
        assertEquals(html, HtmlResponseDecoder.decode(html.toByteArray(latin), "Text/HTML; CHARSET = \"ISO-8859-1\""))
    }

    @Test fun recognizesMetaAndHttpEquivWithReorderedAttributes() {
        val html = "<head><meta charset=windows-1252></head><p>$text</p>"
        assertEquals(html, HtmlResponseDecoder.decode(html.toByteArray(latin), "text/html"))
        val equiv = "<head><META content='text/html; charset=windows-1252' HTTP-EQUIV='Content-Type'></head><p>$text</p>"
        assertEquals(equiv, HtmlResponseDecoder.decode(equiv.toByteArray(latin), "text/html; charset=unknown-encoding"))
    }

    @Test fun ignoresDeclarationsInCommentsScriptsAndBody() {
        val html = "<head><!-- <meta charset=windows-1252> --><script>let s='<meta charset=windows-1252>'</script></head><body><meta charset=windows-1252><p>$text</p>"
        assertEquals(html, HtmlResponseDecoder.decode(html.toByteArray(), "text/html"))
    }

    @Test fun preservesUtf8AndRecoversUndeclaredLegacyBytes() {
        assertEquals(text, HtmlResponseDecoder.decode(text.toByteArray(), "text/html"))
        assertEquals(text, HtmlResponseDecoder.decode(text.toByteArray(latin), "text/html"))
    }

    @Test fun rejectsNonHtmlMimeTypesAndNonRedirect3xx() {
        assertTrue(HtmlResponseDecoder.accepts("Text/HTML; charset=utf-8"))
        assertTrue(HtmlResponseDecoder.accepts("application/xhtml+xml"))
        assertTrue(HtmlResponseDecoder.accepts(""))
        assertFalse(HtmlResponseDecoder.accepts("application/json; hint=text/html"))
        assertFalse(HtmlResponseDecoder.accepts("text/html-invalid"))
        assertFalse(HtmlResponseDecoder.accepts("application/pdf"))
        listOf(301, 302, 303, 307, 308).forEach { assertTrue(HtmlResponseDecoder.isRedirect(it)) }
        listOf(200, 304, 305, 401, 403).forEach { assertFalse(HtmlResponseDecoder.isRedirect(it)) }
    }
}
