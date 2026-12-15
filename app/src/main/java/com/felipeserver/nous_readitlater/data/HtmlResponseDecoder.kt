package com.felipeserver.nous_readitlater.data

import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.util.Locale

/** Bounded HTML decoding before the extractor. Never executes page content. */
internal object HtmlResponseDecoder {
    private val charsetParameter = Regex("""(?:^|;)\s*charset\s*=\s*(?:"([^"]+)"|'([^']+)'|([^;\s]+))""", RegexOption.IGNORE_CASE)
    private val ignored = Regex("""<!--[\s\S]*?(?:-->|$)|<(script|style)\b[^>]*>[\s\S]*?(?:</\1\s*>|$)""", RegexOption.IGNORE_CASE)
    private val meta = Regex("""<meta\b(?:[^>"']|"[^"]*"|'[^']*')*>""", RegexOption.IGNORE_CASE)
    private val attribute = Regex("""([^\s=/"'<>]+)(?:\s*=\s*(?:"([^"]*)"|'([^']*)'|([^\s"'=<>]+)))?""")
    private val bodyStart = Regex("""</head\s*>|<body\b""", RegexOption.IGNORE_CASE)
    private val legacy = Charset.forName("windows-1252")

    fun accepts(contentType: String): Boolean =
        contentType.substringBefore(';').trim().lowercase(Locale.ROOT) in
            setOf("", "text/html", "application/xhtml+xml")

    fun isRedirect(status: Int): Boolean = status in setOf(301, 302, 303, 307, 308)

    fun decode(bytes: ByteArray, contentType: String): String {
        fun starts(vararg prefix: Int) = bytes.size >= prefix.size &&
            prefix.indices.all { bytes[it].toInt() and 0xff == prefix[it] }
        when {
            starts(0xef, 0xbb, 0xbf) -> return String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
            starts(0xff, 0xfe) -> return String(bytes, 2, bytes.size - 2, Charsets.UTF_16LE)
            starts(0xfe, 0xff) -> return String(bytes, 2, bytes.size - 2, Charsets.UTF_16BE)
        }
        val transport = charsetLabel(contentType)?.let(::resolve)
        if (transport != null) return bytes.toString(transport)
        val sniff = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        val clean = ignored.replace(sniff, "")
        val head = clean.substring(0, bodyStart.find(clean)?.range?.first ?: clean.length)
        for (tag in meta.findAll(head)) {
            val attrs = attribute.findAll(tag.value.removePrefix("<").dropLast(1))
                .associate { match ->
                    match.groupValues[1].lowercase(Locale.ROOT) to
                        match.groupValues.drop(2).firstOrNull(String::isNotEmpty).orEmpty()
                }
            val label = attrs["charset"]?.takeIf(String::isNotBlank)
                ?: if (attrs["http-equiv"]?.equals("content-type", true) == true)
                    attrs["content"]?.let(::charsetLabel) else null
            val encoding = label?.let(::resolve) ?: continue
            // A UTF-16 declaration in an ASCII HTML meta tag is not a UTF-16 BOM.
            return bytes.toString(if (encoding.name().startsWith("UTF-16")) Charsets.UTF_8 else encoding)
        }
        // Preserve the existing UTF-8 default whenever the byte stream is valid.
        // Legacy HTML without a declaration often uses Windows-1252.
        return try {
            Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes)).toString()
        } catch (_: CharacterCodingException) {
            bytes.toString(legacy)
        }
    }

    private fun charsetLabel(value: String): String? =
        charsetParameter.find(value)?.groupValues?.drop(1)?.firstOrNull(String::isNotBlank)

    private fun resolve(label: String): Charset? {
        val name = label.trim().lowercase(Locale.ROOT)
        if (name in setOf("iso-8859-1", "iso8859-1", "latin1", "latin-1", "us-ascii", "ascii")) return legacy
        return runCatching { Charset.forName(name) }.getOrNull()
            ?.let { if (it == Charsets.ISO_8859_1 || it == Charsets.US_ASCII) legacy else it }
    }
}
