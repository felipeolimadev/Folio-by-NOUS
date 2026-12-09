package com.felipeserver.nous_readitlater.sync

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.accounts.Account
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class GoogleSignIn(val email: String, val subject: String, val idToken: String)
sealed interface DriveAuthorizationResult {
    data class Granted(val accessToken: String) : DriveAuthorizationResult
    data class RequiresUserConsent(val pendingIntent: IntentSender) : DriveAuthorizationResult
}

/** Sign-in and Drive authorization are deliberately separate user-visible steps. */
object DriveAuthorization {
    const val APP_DATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    private val appDataScope = Scope(APP_DATA_SCOPE)

    suspend fun signIn(activity: Activity, webClientId: String): GoogleSignIn {
        require(webClientId.isNotBlank()) { "Google Web client ID is not configured" }
        val option = GetGoogleIdOption.Builder()
            .setServerClientId(webClientId)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = CredentialManager.create(activity).getCredential(activity, request).credential
        val google = GoogleIdTokenCredential.createFrom(credential.data)
        val subject = runCatching {
            val payload = google.idToken.split('.')[1]
            org.json.JSONObject(String(android.util.Base64.decode(payload, android.util.Base64.URL_SAFE or android.util.Base64.NO_WRAP), Charsets.UTF_8)).getString("sub")
        }.getOrElse { throw IllegalStateException("Google sign-in token did not include a subject", it) }
        return GoogleSignIn(google.id, subject, google.idToken)
    }

    /** Requests appDataFolder access. Resolve RequiresUserConsent.pendingIntent in the foreground UI. */
    suspend fun authorize(context: Context, account: DriveAccount): DriveAuthorizationResult {
        val request = AuthorizationRequest.builder().setAccount(Account(account.email, "com.google"))
            .setRequestedScopes(listOf(appDataScope)).build()
        val result = Identity.getAuthorizationClient(context).authorize(request).awaitResult()
        return result.asDriveAuthorization()
    }

    /** Call with the result Intent after the consent PendingIntent completes. */
    fun authorizationResultFromIntent(context: Context, data: Intent): DriveAuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data).asDriveAuthorization()

    private fun AuthorizationResult.asDriveAuthorization(): DriveAuthorizationResult =
        if (hasResolution()) DriveAuthorizationResult.RequiresUserConsent(checkNotNull(pendingIntent).intentSender)
        else DriveAuthorizationResult.Granted(checkNotNull(accessToken))

    private suspend fun com.google.android.gms.tasks.Task<AuthorizationResult>.awaitResult(): AuthorizationResult =
        suspendCancellableCoroutine { continuation ->
            addOnSuccessListener { if (continuation.isActive) continuation.resume(it) }
            addOnFailureListener { if (continuation.isActive) continuation.resumeWithException(it) }
        }
}
