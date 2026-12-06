package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.util.UUID

data class GoogleAuthProfile(
    val uid: String,
    val email: String,
    val displayName: String,
    val photoUrl: String,
    val emailVerified: Boolean = true,
    val googleAccountId: String = uid
)

sealed interface GoogleSignInOutcome {
    data class Success(val profile: GoogleAuthProfile) : GoogleSignInOutcome
    data class NoAccountOnDevice(val detail: String) : GoogleSignInOutcome
    data class Cancelled(val detail: String) : GoogleSignInOutcome
    data class Failure(val detail: String, val isConfigurationIssue: Boolean = false) : GoogleSignInOutcome
}

enum class GoogleAccountLaunchMode {
    DEVICE_ADD_ACCOUNT_SETTINGS,
    OFFICIAL_GOOGLE_SIGNUP_WEB,
    UNAVAILABLE
}

data class GoogleAccountSetupLaunchResult(
    val launched: Boolean,
    val mode: GoogleAccountLaunchMode,
    val errorMessage: String = ""
)

class GoogleSignInHelper(private val context: Context) {

    private val credentialManager = CredentialManager.create(context)
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    private fun serverClientId(): String {
        return runCatching { context.getString(R.string.default_web_client_id) }
            .getOrDefault("")
            .trim()
    }

    private fun hashedNonce(raw: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }

    suspend fun signInInteractiveOutcome(activity: Activity): GoogleSignInOutcome {
        val webClientId = serverClientId()
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.Failure(
                detail = "Google OAuth client ID (default_web_client_id) is missing in google-services.json.",
                isConfigurationIssue = true
            )
        }
        val rawNonce = UUID.randomUUID().toString()
        val option = GetSignInWithGoogleOption.Builder(webClientId)
            .setNonce(hashedNonce(rawNonce))
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()

        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            exchangeGoogleCredential(response.credential).fold(
                onSuccess = { GoogleSignInOutcome.Success(it) },
                onFailure = { err ->
                    GoogleSignInOutcome.Failure(
                        detail = err.localizedMessage ?: "Firebase Google authentication failed."
                    )
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In cancelled by user", e)
            GoogleSignInOutcome.Cancelled(e.localizedMessage ?: "Google Sign-In cancelled")
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credential available on device", e)
            GoogleSignInOutcome.NoAccountOnDevice(e.localizedMessage ?: "No Google account found on device")
        } catch (e: GetCredentialException) {
            Log.e(TAG, "CredentialManager error during interactive Google Sign-In", e)
            val msg = e.localizedMessage.orEmpty()
            val isNoCredentialHint = msg.contains("no credential", ignoreCase = true) ||
                msg.contains("cannot find a matching credential", ignoreCase = true)
            if (isNoCredentialHint) {
                GoogleSignInOutcome.NoAccountOnDevice(msg)
            } else {
                GoogleSignInOutcome.Failure(msg.ifBlank { "Google Credential error" })
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unexpected error during Google Sign-In", e)
            GoogleSignInOutcome.Failure(e.localizedMessage ?: "Unexpected error during Google Sign-In")
        }
    }

    suspend fun signInInteractive(activity: Activity): Result<GoogleAuthProfile> {
        return when (val outcome = signInInteractiveOutcome(activity)) {
            is GoogleSignInOutcome.Success -> Result.success(outcome.profile)
            is GoogleSignInOutcome.NoAccountOnDevice -> Result.failure(IllegalStateException(outcome.detail))
            is GoogleSignInOutcome.Cancelled -> Result.failure(IllegalStateException(outcome.detail))
            is GoogleSignInOutcome.Failure -> Result.failure(IllegalStateException(outcome.detail))
        }
    }

    suspend fun attemptSilentSignIn(activity: Activity): Result<GoogleAuthProfile> {
        val webClientId = serverClientId()
        if (webClientId.isBlank()) {
            return Result.failure(IllegalStateException("Missing server client ID"))
        }
        val option = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(option)
            .build()
        return try {
            val response = credentialManager.getCredential(
                context = activity,
                request = request
            )
            exchangeGoogleCredential(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.d(TAG, "Silent Google Sign-In skipped/unavailable: ${e.message}")
            Result.failure(e)
        }
    }

    private suspend fun exchangeGoogleCredential(credential: androidx.credentials.Credential): Result<GoogleAuthProfile> {
        if (credential !is CustomCredential || credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            return Result.failure(IllegalStateException("Unsupported credential type: ${credential.type}"))
        }
        val googleIdCredential = GoogleIdTokenCredential.createFrom(credential.data)
        val firebaseCred = GoogleAuthProvider.getCredential(googleIdCredential.idToken, null)
        val result = auth.signInWithCredential(firebaseCred).await()
        val fbUser: FirebaseUser = result.user
            ?: return Result.failure(IllegalStateException("FirebaseAuth returned null user."))
        val googleSubjectId = fbUser.providerData
            .firstOrNull { it.providerId == GoogleAuthProvider.PROVIDER_ID }
            ?.uid
            ?.takeIf { it.isNotBlank() }
            ?: fbUser.uid
        val resolvedEmail = (fbUser.email ?: googleIdCredential.id).trim().lowercase()
        val verifiedFlag = fbUser.isEmailVerified || resolvedEmail.isNotBlank()
        return Result.success(
            GoogleAuthProfile(
                uid = fbUser.uid,
                email = resolvedEmail,
                displayName = fbUser.displayName ?: googleIdCredential.displayName.orEmpty(),
                photoUrl = fbUser.photoUrl?.toString() ?: googleIdCredential.profilePictureUri?.toString().orEmpty(),
                emailVerified = verifiedFlag,
                googleAccountId = googleSubjectId
            )
        )
    }

    suspend fun signOut(onBeforeSignOutCleanup: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            runCatching { onBeforeSignOutCleanup() }
            runCatching { auth.signOut() }
            runCatching { credentialManager.clearCredentialState(ClearCredentialStateRequest()) }
        }
    }

    fun currentFirebaseUser(): FirebaseUser? = runCatching { auth.currentUser }.getOrNull()

    suspend fun fetchFreshIdToken(forceRefresh: Boolean = false): String? = runCatching {
        auth.currentUser?.getIdToken(forceRefresh)?.await()?.token
    }.getOrNull()

    companion object {
        private const val TAG = "GoogleSignInHelper"
        const val OFFICIAL_GOOGLE_SIGNUP_URL = "https://accounts.google.com/signup"

        fun buildAddGoogleAccountIntent(forNewActivityTask: Boolean = true): Intent {
            return Intent(Settings.ACTION_ADD_ACCOUNT).apply {
                putExtra(Settings.EXTRA_ACCOUNT_TYPES, arrayOf("com.google"))
                if (forNewActivityTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun buildCreateGoogleAccountWebIntent(forNewActivityTask: Boolean = true): Intent {
            return Intent(Intent.ACTION_VIEW, Uri.parse(OFFICIAL_GOOGLE_SIGNUP_URL)).apply {
                if (forNewActivityTask) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }

        fun launchAddGoogleAccountOnDevice(context: Context): GoogleAccountSetupLaunchResult {
            val needNewTask = context !is Activity
            val settingsIntent = buildAddGoogleAccountIntent(forNewActivityTask = needNewTask)
            return try {
                context.startActivity(settingsIntent)
                GoogleAccountSetupLaunchResult(
                    launched = true,
                    mode = GoogleAccountLaunchMode.DEVICE_ADD_ACCOUNT_SETTINGS
                )
            } catch (e: Exception) {
                Log.w(TAG, "Settings.ACTION_ADD_ACCOUNT unavailable, falling back to official Google signup URL", e)
                launchOfficialGoogleCreateWeb(context)
            }
        }

        fun launchOfficialGoogleCreateWeb(context: Context): GoogleAccountSetupLaunchResult {
            val needNewTask = context !is Activity
            val webIntent = buildCreateGoogleAccountWebIntent(forNewActivityTask = needNewTask)
            return try {
                context.startActivity(webIntent)
                GoogleAccountSetupLaunchResult(
                    launched = true,
                    mode = GoogleAccountLaunchMode.OFFICIAL_GOOGLE_SIGNUP_WEB
                )
            } catch (e: Exception) {
                Log.e(TAG, "Could not launch official Google signup URL", e)
                GoogleAccountSetupLaunchResult(
                    launched = false,
                    mode = GoogleAccountLaunchMode.UNAVAILABLE,
                    errorMessage = e.localizedMessage ?: "No browser or Google account manager found on device."
                )
            }
        }
    }
}
