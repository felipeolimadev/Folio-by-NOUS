package com.felipeserver.nous_readitlater.sync

import androidx.credentials.exceptions.NoCredentialException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleAuthDiagnosticsTest {
    @Test fun clientIdFormat() {
        assertTrue(GoogleAuthDiagnostics.isWebClientId("123456789-example.apps.googleusercontent.com"))
        assertTrue(GoogleAuthDiagnostics.isWebClientId(" 123456789-example.apps.googleusercontent.com "))
        assertFalse(GoogleAuthDiagnostics.isWebClientId(""))
        assertFalse(GoogleAuthDiagnostics.isWebClientId("example"))
    }

    @Test fun separatesLoginFromDriveFailure() {
        assertEquals("FOLIO-LOGIN-NO_ACCOUNT", GoogleAuthDiagnostics.classify("login", NoCredentialException()).code)
        assertEquals("FOLIO-DRIVE-UNEXPECTED", GoogleAuthDiagnostics.classify("drive", IllegalStateException("sensitive")).code)
        assertEquals("FOLIO-LOGIN-CONFIG", GoogleAuthDiagnostics.classify("login", IllegalArgumentException()).code)
    }
}
