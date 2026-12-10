package com.azanahmed.cadreprep.core.ads

import com.azanahmed.cadreprep.core.model.AdPlacement
import com.azanahmed.cadreprep.core.model.ConsentUiState
import com.azanahmed.cadreprep.core.model.EntitlementSummary

/**
 * Central AdMob readiness policy.
 *
 * Phase 7B Rules:
 * - [adsEnabled] is false by design (no AdMob App ID or live/test ad unit IDs configured yet).
 * - Assessment & scoring screens are ALWAYS blocked regardless of feature flags or tier.
 * - Supporter tier (`isAdFree = true`) disables all ads.
 * - UMP consent (`OBTAINED` or `NOT_REQUIRED`) is mandatory before any future ad load.
 */
object AdPolicy {
    const val DEFAULT_ADS_ENABLED: Boolean = false

    fun canShowAdAt(
        placement: AdPlacement,
        entitlementSummary: EntitlementSummary,
        consentState: ConsentUiState,
        adsEnabled: Boolean = DEFAULT_ADS_ENABLED,
    ): Boolean {
        if (!adsEnabled) return false
        if (placement.isAssessmentScreen) return false
        if (entitlementSummary.isAdFree) return false
        return consentState == ConsentUiState.OBTAINED || consentState == ConsentUiState.NOT_REQUIRED
    }
}
