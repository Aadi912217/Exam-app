package com.azanahmed.cadreprep.core.model

enum class EntitlementTier {
    FREE,
    SUPPORTER,
}

enum class EntitlementStatus {
    ACTIVE,
    GRACE_PERIOD,
    EXPIRED,
    REVOKED,
    UNVERIFIED_PENDING_BACKEND,
}

enum class VerificationSource {
    LOCAL_FREE_BASELINE,
    GOOGLE_PLAY_SERVER_VERIFIED,
    UNVERIFIED_CLIENT_CLAIM,
}

enum class BillingConnectionState {
    DISABLED_PHASE_7B,
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    UNAVAILABLE,
}

enum class ConsentUiState {
    DISABLED_PHASE_7B,
    UNKNOWN,
    NOT_REQUIRED,
    REQUIRED,
    OBTAINED,
}

enum class AdPlacement(
    val isAssessmentScreen: Boolean,
    val description: String,
) {
    HOME_BANNER_SLOT_FUTURE(
        isAssessmentScreen = false,
        description = "Optional future non-intrusive Home card footer (inactive in Phase 7B)",
    ),
    PACK_CATALOG_FOOTER_FUTURE(
        isAssessmentScreen = false,
        description = "Optional future Content Pack browser footer (inactive in Phase 7B)",
    ),
    PRACTICE_RUNNER(
        isAssessmentScreen = true,
        description = "Active practice question runner — ads permanently prohibited",
    ),
    MOCK_RUNNER(
        isAssessmentScreen = true,
        description = "Timed mock exam runner — ads permanently prohibited",
    ),
    DAILY_CHALLENGE_RUNNER(
        isAssessmentScreen = true,
        description = "Daily Challenge runner — ads permanently prohibited",
    ),
    EXAM_RESULT_SCORING(
        isAssessmentScreen = true,
        description = "Scoring & result reveal — ads permanently prohibited",
    ),
    MISTAKES_REVIEW(
        isAssessmentScreen = true,
        description = "Mistakes & revision review — ads permanently prohibited",
    ),
}

data class BillingProductUi(
    val productId: String,
    val title: String,
    val description: String,
    val tier: EntitlementTier,
    val priceLabel: String,
    val isSubscription: Boolean,
    val isPurchaseEnabled: Boolean,
)

data class ResolvedEntitlement(
    val entitlementId: String,
    val productId: String,
    val tier: EntitlementTier,
    val effectiveStatus: EntitlementStatus,
    val verificationSource: VerificationSource,
    val expiresAtEpochMs: Long?,
    val graceUntilEpochMs: Long?,
    val lastVerifiedAtEpochMs: Long,
)

data class EntitlementSummary(
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    val activeTier: EntitlementTier = EntitlementTier.FREE,
    val status: EntitlementStatus = EntitlementStatus.ACTIVE,
    val isAdFree: Boolean = false,
    val activeEntitlements: List<ResolvedEntitlement> = emptyList(),
    val ignoredUnverifiedCount: Int = 0,
    val hasExpiredOrRevokedNotice: Boolean = false,
    val offlineGraceActiveUntilEpochMs: Long? = null,
    val lastVerifiedAtEpochMs: Long? = null,
    // Non-lockout policy guarantees: core preparation stays unlocked permanently
    val isCoreStudyUnlocked: Boolean = true,
    val isAnalyticsUnlocked: Boolean = true,
    val isDailyChallengeUnlocked: Boolean = true,
    val isAiTutorUnlocked: Boolean = true,
    val isHistoryPreserved: Boolean = true,
) {
    val isSupporterActive: Boolean
        get() = activeTier == EntitlementTier.SUPPORTER &&
            (status == EntitlementStatus.ACTIVE || status == EntitlementStatus.GRACE_PERIOD)
}
