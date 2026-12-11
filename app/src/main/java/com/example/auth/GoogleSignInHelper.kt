package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.MutableContextWrapper
import android.util.Base64
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.BuildConfig
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import java.security.SecureRandom
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class GoogleAccountProfile(
    val uid: String,
    val email: String,
    val displayName: String?,
    val photoUrl: String?,
    val idToken: String
)

class GoogleSignInConfigException(message: String) : IllegalStateException(message)

class GoogleSignInCancelledException(message: String) : IllegalStateException(message)

object GoogleSignInHelper {
    private const val TAG = "GoogleSignInHelper"
    private const val PLACEHOLDER_CLIENT_ID = "YOUR_GOOGLE_WEB_CLIENT_ID"

    fun resolveWebClientId(context: Context): String {
        val buildConfigClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (buildConfigClientId.isNotEmpty() && buildConfigClientId != PLACEHOLDER_CLIENT_ID) {
            return buildConfigClientId
        }
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId != 0) {
            val fromRes = context.getString(resId).trim()
            if (fromRes.isNotEmpty() && !fromRes.contains("placeholder", ignoreCase = true)) {
                return fromRes
            }
        }
        return ""
    }

    fun isWebClientIdConfigured(context: Context): Boolean =
        resolveWebClientId(context).isNotBlank()

    suspend fun signInWithGoogle(context: Context): Result<GoogleAccountProfile> {
        val webClientId = resolveWebClientId(context)
        if (webClientId.isBlank()) {
            return Result.failure(
                GoogleSignInConfigException(
                    "Gunakan akses akun lokal atau login Google saat client ID tersedia."
                )
            )
        }

        val activity = context.findActivity()
            ?: return Result.failure(
                IllegalStateException("Aktivitas layar tidak tersedia untuk menampilkan dialog Login Google.")
            )

        val nonce = generateSecureRandomNonce()
        val option = GetSignInWithGoogleOption.Builder(serverClientId = webClientId)
            .setNonce(nonce)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        val credentialManager = CredentialManager.create(activity)
        val mutableContext = MutableContextWrapper(activity)

        return try {
            val response = credentialManager.getCredential(
                request = request,
                context = mutableContext
            )
            parseAndValidateCredential(
                credential = response.credential,
                expectedClientId = webClientId,
                expectedNonce = nonce
            )
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google sign-in was cancelled or configuration rejected: ${e.message}")
            Result.failure(
                GoogleSignInCancelledException("Login Google dibatalkan.")
            )
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device: ${e.message}")
            Result.failure(
                IllegalStateException(
                    "Tidak ditemukan akun Google aktif di perangkat. Tambahkan akun Google di Pengaturan perangkat lalu coba lagi."
                )
            )
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during Google sign-in", e)
            Result.failure(
                IllegalStateException(e.errorMessage?.toString() ?: "Gagal melakukan Login Google.")
            )
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google sign-in", e)
            Result.failure(
                IllegalStateException(e.message ?: "Terjadi kesalahan saat Login Google.")
            )
        }
    }

    suspend fun signOut(context: Context) {
        withContext(NonCancellable) {
            try {
                CredentialManager.create(context.applicationContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            } catch (e: ClearCredentialException) {
                Log.w(TAG, "Unable to clear credential state on sign-out: ${e.message}")
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error clearing credential state: ${e.message}")
            }
        }
    }

    private fun parseAndValidateCredential(
        credential: androidx.credentials.Credential,
        expectedClientId: String,
        expectedNonce: String
    ): Result<GoogleAccountProfile> {
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return Result.failure(IllegalStateException("Jenis kredensial Google tidak dikenali."))
        }

        val googleCred = try {
            GoogleIdTokenCredential.createFrom(credential.data)
        } catch (e: GoogleIdTokenParsingException) {
            Log.e(TAG, "Invalid Google ID token response", e)
            return Result.failure(IllegalStateException("Token akun Google tidak valid."))
        }

        val claims = decodeAndVerifyJwtClaims(
            idToken = googleCred.idToken,
            expectedClientId = expectedClientId,
            expectedNonce = expectedNonce
        ).getOrElse { err ->
            return Result.failure(err)
        }

        val sub = claims.optString("sub").trim()
        val email = claims.optString("email").trim().ifBlank { googleCred.id.trim() }
        val emailVerified = claims.optBoolean("email_verified", false)

        if (sub.isEmpty() || email.isEmpty() || !emailVerified) {
            return Result.failure(
                IllegalStateException("Email Google belum terverifikasi atau data akun tidak lengkap.")
            )
        }

        val displayName = googleCred.displayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: claims.optString("name").trim().takeIf { it.isNotEmpty() }
        val photoUrl = googleCred.profilePictureUri?.toString()
            ?: claims.optString("picture").trim().takeIf { it.isNotEmpty() }

        return Result.success(
            GoogleAccountProfile(
                uid = sub,
                email = email,
                displayName = displayName,
                photoUrl = photoUrl,
                idToken = googleCred.idToken
            )
        )
    }

    private fun decodeAndVerifyJwtClaims(
        idToken: String,
        expectedClientId: String,
        expectedNonce: String
    ): Result<JSONObject> {
        val parts = idToken.split('.')
        if (parts.size != 3) {
            return Result.failure(IllegalStateException("Format token Google ID tidak valid."))
        }
        val payloadJson = try {
            val decodedBytes = Base64.decode(
                parts[1],
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            JSONObject(String(decodedBytes, Charsets.UTF_8))
        } catch (e: Exception) {
            return Result.failure(IllegalStateException("Gagal membaca klaim token Google."))
        }

        val issuer = payloadJson.optString("iss").trim()
        if (issuer != "https://accounts.google.com" && issuer != "accounts.google.com") {
            return Result.failure(IllegalStateException("Penerbit token Google tidak valid."))
        }

        val audience = payloadJson.optString("aud").trim()
        if (audience != expectedClientId) {
            return Result.failure(IllegalStateException("Client ID token Google tidak cocok dengan aplikasi."))
        }

        val expSeconds = payloadJson.optLong("exp", 0L)
        val nowSeconds = System.currentTimeMillis() / 1000L
        if (expSeconds <= nowSeconds) {
            return Result.failure(IllegalStateException("Sesi token Google sudah kedaluwarsa. Coba login ulang."))
        }

        val tokenNonce = payloadJson.optString("nonce").trim()
        if (tokenNonce.isNotEmpty() && tokenNonce != expectedNonce) {
            return Result.failure(IllegalStateException("Nonce keamanan token Google tidak cocok."))
        }

        return Result.success(payloadJson)
    }

    private fun generateSecureRandomNonce(byteLength: Int = 32): String {
        val randomBytes = ByteArray(byteLength)
        SecureRandom().nextBytes(randomBytes)
        return Base64.encodeToString(
            randomBytes,
            Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING
        )
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
