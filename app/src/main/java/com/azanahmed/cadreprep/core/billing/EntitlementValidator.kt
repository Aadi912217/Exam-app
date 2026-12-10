package com.azanahmed.cadreprep.core.billing

import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementSummary
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.ResolvedEntitlement
import com.azanahmed.cadreprep.core.model.VerificationSource
import kotlin.math.min

/**
 * Pure deterministic entitlement evaluator.
 *
 * Security invariants enforced here:
 * 1. Client-side purchase claims are NEVER trusted without a server-verified record.
 * 2. Offline grace windows are strictly bounded (max [MAX_OFFLINE_GRACE_MS] from last verification).
 * 3. Core preparation features, past attempt history, analytics, and AI Tutor remain permanently unlocked.
 */
object EntitlementValidator {
    const val MAX_OFFLINE_GRACE_MS: Long = 7L * 24L * 60L * 60L * 1000L

    fun evaluate(
        ownerId: String,
        records: List<EntitlementCacheEntity>,
        nowEpochMs: Long,
    ): EntitlementSummary {
        var ignoredUnverifiedCount = 0
        var hasExpiredOrRevokedNotice = false
        val resolvedActive = mutableListOf<ResolvedEntitlement>()

        records.filter { it.ownerId == ownerId }.forEach { entity ->
            if (!entity.isVerifiedServerRecord ||
                entity.verificationSource != VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED
            ) {
                ignoredUnverifiedCount += 1
                return@forEach
            }

            if (entity.lastVerifiedAtEpochMs <= 0L || entity.lastVerifiedAtEpochMs > nowEpochMs + 300_000L) {
                ignoredUnverifiedCount += 1
                return@forEach
            }

            val effectiveStatus = resolveEffectiveStatus(entity, nowEpochMs)
            when (effectiveStatus) {
                EntitlementStatus.ACTIVE,
                EntitlementStatus.GRACE_PERIOD,
                -> {
                    if (entity.tier == EntitlementTier.SUPPORTER) {
                        resolvedActive += ResolvedEntitlement(
                            entitlementId = entity.entitlementId,
                            productId = entity.productId,
                            tier = entity.tier,
                            effectiveStatus = effectiveStatus,
                            verificationSource = entity.verificationSource,
                            expiresAtEpochMs = entity.expiresAtEpochMs,
                            graceUntilEpochMs = computeBoundedGraceEnd(entity),
                            lastVerifiedAtEpochMs = entity.lastVerifiedAtEpochMs,
                        )
                    }
                }
                EntitlementStatus.EXPIRED,
                EntitlementStatus.REVOKED,
                -> {
                    hasExpiredOrRevokedNotice = true
                }
                EntitlementStatus.UNVERIFIED_PENDING_BACKEND -> {
                    ignoredUnverifiedCount += 1
                }
            }
        }

        val activeSupporter = resolvedActive.firstOrNull { it.effectiveStatus == EntitlementStatus.ACTIVE }
            ?: resolvedActive.firstOrNull { it.effectiveStatus == EntitlementStatus.GRACE_PERIOD }

        val activeTier = if (activeSupporter != null) EntitlementTier.SUPPORTER else EntitlementTier.FREE
        val summaryStatus = activeSupporter?.effectiveStatus ?: EntitlementStatus.ACTIVE
        val graceEnd = if (summaryStatus == EntitlementStatus.GRACE_PERIOD) {
            activeSupporter?.graceUntilEpochMs
        } else {
            null
        }
        val latestVerified = resolvedActive.maxOfOrNull { it.lastVerifiedAtEpochMs }
            ?: records.filter { it.isVerifiedServerRecord }.maxOfOrNull { it.lastVerifiedAtEpochMs }

        return EntitlementSummary(
            ownerId = ownerId,
            activeTier = activeTier,
            status = summaryStatus,
            isAdFree = activeSupporter != null,
            activeEntitlements = resolvedActive,
            ignoredUnverifiedCount = ignoredUnverifiedCount,
            hasExpiredOrRevokedNotice = hasExpiredOrRevokedNotice,
            offlineGraceActiveUntilEpochMs = graceEnd,
            lastVerifiedAtEpochMs = latestVerified,
            isCoreStudyUnlocked = true,
            isAnalyticsUnlocked = true,
            isDailyChallengeUnlocked = true,
            isAiTutorUnlocked = true,
            isHistoryPreserved = true,
        )
    }

    private fun resolveEffectiveStatus(
        entity: EntitlementCacheEntity,
        nowEpochMs: Long,
    ): EntitlementStatus {
        return when (entity.status) {
            EntitlementStatus.REVOKED -> EntitlementStatus.REVOKED
            EntitlementStatus.EXPIRED -> EntitlementStatus.EXPIRED
            EntitlementStatus.UNVERIFIED_PENDING_BACKEND -> EntitlementStatus.UNVERIFIED_PENDING_BACKEND
            EntitlementStatus.ACTIVE,
            EntitlementStatus.GRACE_PERIOD,
            -> {
                val expiresAt = entity.expiresAtEpochMs
                if (expiresAt == null || nowEpochMs <= expiresAt) {
                    EntitlementStatus.ACTIVE
                } else {
                    val boundedGrace = computeBoundedGraceEnd(entity)
                    if (boundedGrace != null && nowEpochMs <= boundedGrace) {
                        EntitlementStatus.GRACE_PERIOD
                    } else {
                        EntitlementStatus.EXPIRED
                    }
                }
            }
        }
    }

    private fun computeBoundedGraceEnd(entity: EntitlementCacheEntity): Long? {
        val rawGrace = entity.graceUntilEpochMs ?: return null
        val hardCap = entity.lastVerifiedAtEpochMs + MAX_OFFLINE_GRACE_MS
        return min(rawGrace, hardCap)
    }
}
