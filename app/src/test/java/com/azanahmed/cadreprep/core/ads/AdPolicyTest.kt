package com.azanahmed.cadreprep.core.ads

import com.azanahmed.cadreprep.core.model.AdPlacement
import com.azanahmed.cadreprep.core.model.ConsentUiState
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementSummary
import com.azanahmed.cadreprep.core.model.EntitlementTier
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdPolicyTest {

    private val freeSummary = EntitlementSummary(
        activeTier = EntitlementTier.FREE,
        status = EntitlementStatus.ACTIVE,
        isAdFree = false,
    )

    private val supporterSummary = EntitlementSummary(
        activeTier = EntitlementTier.SUPPORTER,
        status = EntitlementStatus.ACTIVE,
        isAdFree = true,
    )

    @Test
    fun `Phase 7B default disables all ad placements including home and catalog`() {
        AdPlacement.entries.forEach { placement ->
            assertFalse(
                "Expected $placement disabled in Phase 7B default",
                AdPolicy.canShowAdAt(
                    placement = placement,
                    entitlementSummary = freeSummary,
                    consentState = ConsentUiState.OBTAINED,
                ),
            )
        }
    }

    @Test
    fun `assessment and result screens are strictly blocked even when ads flag and consent are enabled`() {
        val blockedPlacements = listOf(
            AdPlacement.PRACTICE_RUNNER,
            AdPlacement.MOCK_RUNNER,
            AdPlacement.DAILY_CHALLENGE_RUNNER,
            AdPlacement.EXAM_RESULT_SCORING,
            AdPlacement.MISTAKES_REVIEW,
        )
        blockedPlacements.forEach { placement ->
            assertFalse(
                "Expected assessment placement $placement permanently blocked",
                AdPolicy.canShowAdAt(
                    placement = placement,
                    entitlementSummary = freeSummary,
                    consentState = ConsentUiState.OBTAINED,
                    adsEnabled = true,
                ),
            )
        }
    }

    @Test
    fun `supporter tier is ad-free and missing UMP consent blocks ads on non-assessment slots`() {
        assertFalse(
            AdPolicy.canShowAdAt(
                placement = AdPlacement.HOME_BANNER_SLOT_FUTURE,
                entitlementSummary = supporterSummary,
                consentState = ConsentUiState.OBTAINED,
                adsEnabled = true,
            ),
        )
        assertFalse(
            AdPolicy.canShowAdAt(
                placement = AdPlacement.HOME_BANNER_SLOT_FUTURE,
                entitlementSummary = freeSummary,
                consentState = ConsentUiState.REQUIRED,
                adsEnabled = true,
            ),
        )
        assertTrue(
            AdPolicy.canShowAdAt(
                placement = AdPlacement.HOME_BANNER_SLOT_FUTURE,
                entitlementSummary = freeSummary,
                consentState = ConsentUiState.OBTAINED,
                adsEnabled = true,
            ),
        )
    }

    @Test
    fun `DefaultAdConsentManager reports DISABLED_PHASE_7B when ads are inactive`() = runBlocking {
        val manager = DefaultAdConsentManager(adsFeatureEnabled = false)
        manager.refreshConsentReadiness()
        assertFalse(manager.adsFeatureEnabled)
        assertEquals(ConsentUiState.DISABLED_PHASE_7B, manager.consentState.first())
        assertFalse(manager.privacyOptionsRequired.first())
    }
}
