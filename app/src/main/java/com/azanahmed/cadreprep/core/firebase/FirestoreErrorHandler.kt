package com.azanahmed.cadreprep.core.firebase

import android.util.Log
import com.azanahmed.cadreprep.BuildConfig
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class OperationType {
    CREATE,
    UPDATE,
    DELETE,
    LIST,
    GET,
    WRITE,
}

@Serializable
data class FirestoreErrorInfo(
    val error: String,
    val operationType: String,
    val path: String?,
    val code: String?,
    val authInfo: AuthDebugInfo,
)

@Serializable
data class AuthDebugInfo(
    val isSignedIn: Boolean,
    val isAnonymous: Boolean?,
    val providerIds: List<String>,
)

object FirestoreErrorHandler {

    private const val TAG = "FirestoreError"
    private val json = Json { encodeDefaults = true }

    fun handleFirestoreError(
        exception: Exception,
        operationType: OperationType,
        path: String?,
        auth: FirebaseAuth? = null,
    ): FirestoreErrorClassification {
        val firestoreException = generateSequence<Throwable>(exception) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        val code = firestoreException?.code?.name
        val currentUser = runCatching { auth?.currentUser }.getOrNull()
        if (BuildConfig.DEBUG) {
            val errInfo = FirestoreErrorInfo(
                error = exception.message ?: exception::class.java.simpleName,
                operationType = operationType.name.lowercase(),
                path = path,
                code = code,
                authInfo = AuthDebugInfo(
                    isSignedIn = currentUser != null,
                    isAnonymous = currentUser?.isAnonymous,
                    providerIds = currentUser?.providerData?.map { it.providerId }.orEmpty(),
                ),
            )
            runCatching {
                Log.e(TAG, json.encodeToString(errInfo))
            }
        } else {
            runCatching {
                Log.w(
                    TAG,
                    "op=${operationType.name.lowercase()} code=${code ?: exception::class.java.simpleName} signedIn=${currentUser != null}",
                )
            }
        }

        val isPermanent = when (firestoreException?.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED,
            FirebaseFirestoreException.Code.INVALID_ARGUMENT,
            FirebaseFirestoreException.Code.FAILED_PRECONDITION,
            FirebaseFirestoreException.Code.UNAUTHENTICATED,
            FirebaseFirestoreException.Code.OUT_OF_RANGE,
            -> true
            else -> false
        }

        val isNetwork = exception is FirebaseNetworkException ||
            firestoreException?.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            firestoreException?.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED

        val friendlyMessage = when {
            isNetwork -> "Cloud sync paused because the network connection is unavailable."
            firestoreException?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Cloud sync rejected an item that did not satisfy account permissions or content verification rules."
            firestoreException?.code == FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                "Please sign in again with Google to resume cloud sync."
            else -> exception.message ?: "Cloud sync encountered a temporary issue."
        }

        return FirestoreErrorClassification(
            isPermanent = isPermanent,
            isRetryable = !isPermanent,
            friendlyMessage = friendlyMessage,
        )
    }
}

data class FirestoreErrorClassification(
    val isPermanent: Boolean,
    val isRetryable: Boolean,
    val friendlyMessage: String,
)
