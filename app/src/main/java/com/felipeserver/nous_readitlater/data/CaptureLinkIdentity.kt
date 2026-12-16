package com.felipeserver.nous_readitlater.data

import java.net.URI
import java.util.Locale

/** Identity only: never rewrite the stored or fetched URL. In particular,
 * tracking-like parameters, parameter order, raw escapes and fragments can
 * all be meaningful to a server or SPA, so preserve them verbatim. */
internal data class CaptureLinkIdentity(
    val originPrefix: String,
    val port: Int,
    val rawPath: String,
    val rawQuery: String?,
    val rawFragment: String?,
)

internal fun captureLinkIdentity(url: String): CaptureLinkIdentity? = runCatching {
    val uri = URI(url)
    val scheme = uri.scheme?.lowercase(Locale.ROOT)
    val host = uri.host?.lowercase(Locale.ROOT)
    if (scheme !in setOf("http", "https") || host.isNullOrBlank() || uri.rawUserInfo != null) return null
    val defaultPort = if (scheme == "https") 443 else 80
    if (uri.port != -1 && uri.port !in 1..65535) return null
    CaptureLinkIdentity(
        originPrefix = scheme + "://" + host,
        port = if (uri.port == -1) defaultPort else uri.port,
        rawPath = uri.rawPath.orEmpty().ifEmpty { "/" },
        rawQuery = uri.rawQuery,
        rawFragment = uri.rawFragment,
    )
}.getOrNull()
