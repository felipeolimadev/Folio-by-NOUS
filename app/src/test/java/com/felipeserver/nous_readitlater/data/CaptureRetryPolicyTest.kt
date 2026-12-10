package com.felipeserver.nous_readitlater.data

import java.net.SocketTimeoutException
import java.net.ProtocolException
import javax.net.ssl.SSLHandshakeException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CaptureRetryPolicyTest {
    @Test fun retriesTransientFailuresOnlyTwice() {
        assertEquals(500L, CaptureRetryPolicy.delayMillis(SocketTimeoutException(), 1))
        assertEquals(1000L, CaptureRetryPolicy.delayMillis(CaptureHttpException(503), 2))
        assertNull(CaptureRetryPolicy.delayMillis(CaptureHttpException(503), 3))
    }

    @Test fun neverRetriesPermanentHttpOrTlsFailures() {
        listOf(400, 401, 403, 404, 410).forEach {
            assertNull(CaptureRetryPolicy.delayMillis(CaptureHttpException(it), 1))
        }
        assertNull(CaptureRetryPolicy.delayMillis(SSLHandshakeException("invalid certificate"), 1))
        assertNull(CaptureRetryPolicy.delayMillis(ProtocolException("invalid response"), 1))
        assertNull(CaptureRetryPolicy.delayMillis(IllegalArgumentException("invalid URL"), 1))
    }

    @Test fun respectsShortRetryAfterAndDefersLongDelays() {
        assertEquals(3000L, CaptureRetryPolicy.delayMillis(CaptureHttpException(429, "3"), 1))
        assertNull(CaptureRetryPolicy.delayMillis(CaptureHttpException(429, "60"), 1))
        assertNull(CaptureRetryPolicy.delayMillis(CaptureHttpException(429, "Wed, 21 Oct 2026 07:28:00 GMT"), 1))
    }
}
