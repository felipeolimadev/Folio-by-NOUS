package com.felipeserver.nous_readitlater.data

import java.io.IOException
import java.net.ProtocolException
import javax.net.ssl.SSLException

internal class CaptureHttpException(
    val status: Int,
    val retryAfter: String? = null,
) : IOException("O site respondeu com HTTP $status.")

/** Three attempts maximum; never retry permanent HTTP failures or TLS/protocol failures. */
internal object CaptureRetryPolicy {
    private const val MAX_ATTEMPTS = 3
    private val retryableStatuses = setOf(408, 429, 500, 502, 503, 504)

    fun delayMillis(failure: Exception, failedAttempt: Int): Long? {
        if (failedAttempt !in 1 until MAX_ATTEMPTS) return null
        if (failure is SSLException || failure is ProtocolException) return null
        if (failure is CaptureHttpException) {
            if (failure.status !in retryableStatuses) return null
            // Do not retry sooner than requested. Longer/date-form delays belong in
            // the future persistent queue, rather than blocking the foreground UI.
            val header = failure.retryAfter?.trim()?.takeIf(String::isNotEmpty)
            if (header != null) {
                val seconds = header.toLongOrNull() ?: return null
                if (seconds !in 0L..10L) return null
                return maxOf(500L * failedAttempt, seconds * 1000L)
            }
        } else if (failure !is IOException) {
            return null
        }
        return 500L * failedAttempt
    }
}
