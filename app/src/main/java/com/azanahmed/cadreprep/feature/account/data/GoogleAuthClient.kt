package com.azanahmed.cadreprep.feature.account.data

import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AuthenticatedGoogleUser(
    val uid: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
)

sealed interface GoogleSignInAttemptResult {
    data class Success(val user: AuthenticatedGoogleUser) : GoogleSignInAttemptResult
    data object Cancelled : GoogleSignInAttemptResult
    data class Failure(
        val message: String,
        val isUnavailable: Boolean = false,
    ) : GoogleSignInAttemptResult
}

interface GoogleAuthGateway {
    val isConfigured: Boolean

    fun currentSignedInUser(): AuthenticatedGoogleUser?

    suspend fun signInInteractive(activityContext: Context): GoogleSignInAttemptResult

    suspend fun reauthenticateInteractive(activityContext: Context): Result<AuthenticatedGoogleUser>

    suspend fun signOut(activityContext: Context?)

    suspend fun deleteRemoteAuthUser(): Result<Unit>
}

class FirebaseGoogleAuthGateway(
    private val appContext: Context,
    private val firebaseEnvironment: FirebaseEnvironment,
) : GoogleAuthGateway {

    override val isConfigured: Boolean
        get() = firebaseEnvironment.firebaseAuth != null &&
            !firebaseEnvironment.defaultWebClientId.isNullOrBlank()

    override fun currentSignedInUser(): AuthenticatedGoogleUser? {
        val user = firebaseEnvironment.firebaseAuth?.currentUser ?: return null
        return user.toAuthenticatedGoogleUser()
    }

    override suspend fun signInInteractive(activityContext: Context): GoogleSignInAttemptResult {
        val auth = firebaseEnvironment.firebaseAuth
        val webClientId = firebaseEnvironment.defaultWebClientId
        if (auth == null || webClientId.isNullOrBlank()) {
            return GoogleSignInAttemptResult.Failure(
                message = "Firebase Google Sign-In is not configured in this build.",
                isUnavailable = true,
            )
        }

        val tokenResult = requestGoogleIdToken(activityContext, webClientId)
        return when (tokenResult) {
            is TokenAttempt.Cancelled -> GoogleSignInAttemptResult.Cancelled
            is TokenAttempt.Failure -> GoogleSignInAttemptResult.Failure(tokenResult.message)
            is TokenAttempt.Success -> {
                try {
                    val credential = GoogleAuthProvider.getCredential(tokenResult.idToken, null)
                    val authResult = auth.signInWithCredential(credential).await()
                    val firebaseUser = authResult.user
                        ?: return GoogleSignInAttemptResult.Failure("Google sign-in did not return an account.")
                    GoogleSignInAttemptResult.Success(firebaseUser.toAuthenticatedGoogleUser())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Log.w(TAG, "Firebase signInWithCredential failed", e)
                    GoogleSignInAttemptResult.Failure(
                        e.message ?: "Unable to complete Google Sign-In right now.",
                    )
                }
            }
        }
    }

    override suspend fun reauthenticateInteractive(activityContext: Context): Result<AuthenticatedGoogleUser> {
        val auth = firebaseEnvironment.firebaseAuth
            ?: return Result.failure(IllegalStateException("Firebase Auth is not configured."))
        val currentUser = auth.currentUser
            ?: return Result.failure(IllegalStateException("No active Google account session found."))
        val webClientId = firebaseEnvironment.defaultWebClientId
            ?: return Result.failure(IllegalStateException("Missing default_web_client_id for Google re-authentication."))

        return when (val tokenResult = requestGoogleIdToken(activityContext, webClientId)) {
            is TokenAttempt.Cancelled ->
                Result.failure(IllegalStateException("Google verification was cancelled."))
            is TokenAttempt.Failure ->
                Result.failure(IllegalStateException(tokenResult.message))
            is TokenAttempt.Success -> {
                try {
                    val credential = GoogleAuthProvider.getCredential(tokenResult.idToken, null)
                    currentUser.reauthenticate(credential).await()
                    Result.success(currentUser.toAuthenticatedGoogleUser())
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
        }
    }

    override suspend fun signOut(activityContext: Context?) {
        withContext(NonCancellable) {
            val credContext = activityContext ?: appContext
            runCatching {
                CredentialManager.create(credContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }.onFailure {
                Log.w(TAG, "CredentialManager clearCredentialState skipped", it)
            }
            runCatching {
                firebaseEnvironment.firebaseAuth?.signOut()
            }.onFailure {
                Log.w(TAG, "FirebaseAuth signOut error", it)
            }
        }
    }

    override suspend fun deleteRemoteAuthUser(): Result<Unit> {
        val currentUser = firebaseEnvironment.firebaseAuth?.currentUser
            ?: return Result.failure(IllegalStateException("No authenticated user to delete."))
        return try {
            currentUser.delete().await()
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun requestGoogleIdToken(
        activityContext: Context,
        webClientId: String,
    ): TokenAttempt {
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(signInWithGoogleOption)
                .build()
            val response = credentialManager.getCredential(
                request = request,
                context = activityContext,
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                TokenAttempt.Success(googleCred.idToken)
            } else {
                TokenAttempt.Failure("Unsupported credential returned by Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "CredentialManager interactive sign-in cancelled by user or config mismatch", e)
            TokenAttempt.Cancelled
        } catch (e: NoCredentialException) {
            Log.w(TAG, "No Google credentials available on device", e)
            TokenAttempt.Failure("No Google account is available on this device. Please add one in system settings.")
        } catch (e: GetCredentialException) {
            Log.w(TAG, "CredentialManager failed", e)
            TokenAttempt.Failure(e.message ?: "Google Sign-In failed. Please try again.")
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Unexpected sign-in error", e)
            TokenAttempt.Failure(e.message ?: "Unexpected error during Google Sign-In.")
        }
    }

    private fun FirebaseUser.toAuthenticatedGoogleUser(): AuthenticatedGoogleUser =
        AuthenticatedGoogleUser(
            uid = uid,
            displayName = displayName?.take(120),
            email = email?.take(254),
            photoUrl = photoUrl?.toString()?.take(512),
        )

    private sealed interface TokenAttempt {
        data class Success(val idToken: String) : TokenAttempt
        data object Cancelled : TokenAttempt
        data class Failure(val message: String) : TokenAttempt
    }

    companion object {
        private const val TAG = "Auth"
    }
}
