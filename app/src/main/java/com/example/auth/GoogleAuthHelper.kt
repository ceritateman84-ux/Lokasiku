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
import com.google.firebase.auth.FirebaseAuthException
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

    private fun resolveWebClientId(context: Context): String? {
        return try {
            context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun friendlyAuthError(e: FirebaseAuthException): String = when (e.errorCode) {
        "ERROR_NETWORK_REQUEST_FAILED" ->
            "Tidak ada koneksi internet. Periksa jaringan lalu coba lagi."
        "ERROR_USER_DISABLED" ->
            "Akun Google ini sedang dinonaktifkan."
        "ERROR_INVALID_CREDENTIAL" ->
            "Kredensial Google tidak valid. Pilih akun Google lain atau coba lagi."
        "ERROR_OPERATION_NOT_ALLOWED" ->
            "Login Google belum diaktifkan di proyek Firebase."
        else ->
            e.localizedMessage ?: "Gagal memverifikasi akun Google (${e.errorCode})."
    }

    private fun isConfigMismatchMessage(msg: String?): Boolean {
        val m = msg?.lowercase() ?: return false
        return "developer" in m ||
            "10:" in m ||
            "not configured" in m ||
            "not set up" in m ||
            "sha" in m ||
            "mismatch" in m ||
            "reauth" in m
    }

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
        val serverClientId = resolveWebClientId(context) ?: run {
            Log.w(TAG, "default_web_client_id missing; skipping auto sign-in")
            return null
        }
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
        val serverClientId = resolveWebClientId(context)
            ?: return AuthResult.Error(
                "Konfigurasi Firebase (app/google-services.json) tidak ditemukan di build ini."
            )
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
            Log.w(TAG, "Google sign-in cancelled or dismissed: ${e.message}", e)
            if (isConfigMismatchMessage(e.message)) {
                AuthResult.Error(
                    "Sertifikat penandatanganan APK (SHA-1) belum cocok dengan Firebase. Gunakan APK dari AI Studio atau bangun dengan debug.keystore.base64 yang sama."
                )
            } else {
                AuthResult.Cancelled
            }
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            AuthResult.NoCredentials
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during Google sign-in", e)
            val detail = e.errorMessage?.toString() ?: e.message
            if (isConfigMismatchMessage(detail)) {
                AuthResult.Error(
                    "Konfigurasi OAuth / SHA-1 APK tidak cocok dengan Firebase. Pastikan APK ditandatangani dengan keystore yang terdaftar."
                )
            } else {
                AuthResult.Error(detail ?: "Gagal masuk dengan Google.")
            }
        } catch (e: FirebaseAuthException) {
            Log.e(TAG, "FirebaseAuth error during Google sign-in: ${e.errorCode}", e)
            AuthResult.Error(friendlyAuthError(e))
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
