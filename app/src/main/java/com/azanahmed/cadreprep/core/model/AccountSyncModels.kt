package com.azanahmed.cadreprep.core.model

object OwnerScope {
    const val GUEST_OWNER_ID = "guest_local"
    private const val FIREBASE_PREFIX = "firebase:"

    fun forFirebaseUid(uid: String): String {
        require(uid.isNotBlank()) { "Firebase uid cannot be blank." }
        return "$FIREBASE_PREFIX$uid"
    }

    fun isGuest(ownerId: String): Boolean = ownerId == GUEST_OWNER_ID

    fun extractFirebaseUid(ownerId: String): String? =
        if (ownerId.startsWith(FIREBASE_PREFIX) && ownerId.length > FIREBASE_PREFIX.length) {
            ownerId.removePrefix(FIREBASE_PREFIX)
        } else {
            null
        }
}

enum class AuthMode {
    GUEST,
    GOOGLE_SIGNED_IN,
}

enum class FirebaseAvailability {
    AVAILABLE,
    UNCONFIGURED,
    PLAY_SERVICES_UNAVAILABLE,
}

enum class MergeStatus {
    NONE,
    PENDING_CONSENT,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
}

enum class MergeChoice {
    MERGE_GUEST_DATA,
    SIGN_IN_FRESH_NO_MERGE,
    CANCEL,
}

enum class SyncEntityType {
    ACCOUNT_PREFERENCES,
    BOOKMARK,
    ATTEMPT_EVENT,
    PRACTICE_SESSION,
    MOCK_ATTEMPT,
    DAILY_CHALLENGE,
    QUESTION_REPORT,
    CONTENT_PACK_STATE,
}

enum class SyncOperationType {
    UPSERT,
    DELETE,
}

enum class SyncOpStatus {
    PENDING,
    IN_FLIGHT,
    FAILED_RETRYABLE,
    FAILED_PERMANENT,
}

enum class OverallSyncStatus {
    LOCAL_ONLY_GUEST,
    OFFLINE_PENDING,
    SYNCING,
    UP_TO_DATE,
    ATTENTION_NEEDED,
    UNCONFIGURED,
}

enum class ContentPackType {
    QUESTIONS,
    MOCK_BLUEPRINTS,
    COMBINED,
}

enum class ContentPackInstallState {
    AVAILABLE,
    DOWNLOADING,
    INSTALLING,
    INSTALLED,
    UPDATE_AVAILABLE,
    FAILED,
    REMOVED,
}

data class AccountProfile(
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    val firebaseUid: String? = null,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val isGuest: Boolean = true,
    val lastSignedInEpochMs: Long? = null,
    val lastSyncedEpochMs: Long? = null,
) {
    val authMode: AuthMode
        get() = if (isGuest || firebaseUid.isNullOrBlank()) AuthMode.GUEST else AuthMode.GOOGLE_SIGNED_IN

    val displayLabel: String
        get() = when {
            isGuest -> "Guest Workspace"
            !displayName.isNullOrBlank() -> displayName
            !email.isNullOrBlank() -> email
            else -> "Google Account"
        }
}

data class GuestDataSummary(
    val practiceSessionCount: Int = 0,
    val mockAttemptCount: Int = 0,
    val attemptEventCount: Int = 0,
    val bookmarkCount: Int = 0,
    val dailyChallengeCount: Int = 0,
    val reportCount: Int = 0,
    val devExcludedCount: Int = 0,
) {
    val totalSyncableItems: Int
        get() = practiceSessionCount + mockAttemptCount + attemptEventCount + bookmarkCount + dailyChallengeCount + reportCount

    val hasAnyGuestData: Boolean
        get() = totalSyncableItems > 0 || devExcludedCount > 0
}

data class PendingGuestMergePrompt(
    val firebaseUid: String,
    val targetOwnerId: String,
    val displayName: String?,
    val email: String?,
    val photoUrl: String?,
    val guestSummary: GuestDataSummary,
)

data class AccountMergeReport(
    val targetOwnerId: String,
    val mergedSessionsCount: Int,
    val mergedMockAttemptsCount: Int,
    val mergedAttemptEventsCount: Int,
    val mergedBookmarksCount: Int,
    val mergedDailyChallengesCount: Int,
    val mergedReportsCount: Int,
    val skippedDevItemsCount: Int,
    val alreadyCompleted: Boolean = false,
)

data class SyncStatusSummary(
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    val isGuest: Boolean = true,
    val isOnline: Boolean = false,
    val isWifiConnected: Boolean = false,
    val cloudSyncEnabled: Boolean = true,
    val wifiOnlyDownloads: Boolean = true,
    val isSyncRunning: Boolean = false,
    val pendingOpsCount: Int = 0,
    val failedOpsCount: Int = 0,
    val lastSuccessfulSyncEpochMs: Long? = null,
    val lastError: String? = null,
    val overallStatus: OverallSyncStatus = OverallSyncStatus.LOCAL_ONLY_GUEST,
)

data class ContentPackSummary(
    val packId: String,
    val title: String,
    val description: String,
    val packType: ContentPackType,
    val isFree: Boolean,
    val remoteLatestVersion: Int,
    val installedVersion: Int,
    val downloadUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val questionCount: Int,
    val blueprintCount: Int,
    val installState: ContentPackInstallState,
    val progressPercent: Int,
    val lastError: String? = null,
    val installedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = 0L,
) {
    val hasUpdateAvailable: Boolean
        get() = installedVersion > 0 && remoteLatestVersion > installedVersion

    val isInstalled: Boolean
        get() = installedVersion > 0 &&
            (installState == ContentPackInstallState.INSTALLED || installState == ContentPackInstallState.UPDATE_AVAILABLE)
}
