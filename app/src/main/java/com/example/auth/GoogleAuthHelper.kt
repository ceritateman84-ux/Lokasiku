package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

sealed interface AuthResult {
    data class Success(val user: FirebaseUser) : AuthResult
    data object Cancelled : AuthResult
    data object NoCredentials : AuthResult
    data class Error(val message: String) : AuthResult
}

object GoogleAuthHelper {

    private const val TAG = "GoogleAuthHelper"

    /**
     * Silent startup auto-sign-in attempt for returning users.
     * Uses ONLY GetGoogleIdOption with filterByAuthorizedAccounts = true.
     */
    suspend fun attemptAutoSignIn(
        context: Context,
        auth: FirebaseAuth = Firebase.auth,
    ): FirebaseUser? {
        auth.currentUser?.let { return it }
        val activity = context.findActivity() ?: return null
        val serverClientId = context.getString(R.string.default_web_client_id)
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(serverClientId)
                .setAutoSelectEnabled(true)
                .build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(context = activity, request = request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                auth.signInWithCredential(firebaseCred).await().user
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: NoCredentialException) {
            null
        } catch (_: GetCredentialCancellationException) {
            null
        } catch (e: Exception) {
            Log.w(TAG, "Auto sign-in skipped", e)
            null
        }
    }

    /**
     * Explicit interactive Google Sign-In flow invoked ONLY by tapping the visible sign-in button.
     * Uses GetSignInWithGoogleOption (never mixed with other options in the same request).
     */
    suspend fun signInWithGoogle(
        context: Context,
        auth: FirebaseAuth = Firebase.auth,
    ): AuthResult {
        val activity = context.findActivity()
            ?: return AuthResult.Error("Aktivitas tidak tersedia. Coba buka ulang aplikasi.")
        val serverClientId = context.getString(R.string.default_web_client_id)
        return try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(serverClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(context = activity, request = request)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                val firebaseCred = GoogleAuthProvider.getCredential(googleIdToken, null)
                val user = auth.signInWithCredential(firebaseCred).await().user
                if (user != null) {
                    AuthResult.Success(user)
                } else {
                    AuthResult.Error("Gagal memuat akun Google. Silakan coba lagi.")
                }
            } else {
                AuthResult.Error("Tipe kredensial Google tidak didukung.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in cancelled by user", e)
            AuthResult.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            AuthResult.NoCredentials
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during Google sign-in", e)
            AuthResult.Error(e.errorMessage?.toString() ?: e.message ?: "Gagal masuk dengan Google.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google sign-in", e)
            AuthResult.Error(e.localizedMessage ?: "Terjadi kesalahan saat masuk.")
        }
    }

    suspend fun signOut(
        context: Context,
        auth: FirebaseAuth = Firebase.auth,
    ) = withContext(NonCancellable) {
        try {
            val activity = context.findActivity()
            if (activity != null) {
                CredentialManager.create(activity)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to clear credential state", e)
        } finally {
            auth.signOut()
        }
    }
}
