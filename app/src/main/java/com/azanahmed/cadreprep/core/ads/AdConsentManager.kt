package com.azanahmed.cadreprep.core.ads

import com.azanahmed.cadreprep.core.model.ConsentUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface AdConsentManager {
    val adsFeatureEnabled: Boolean
    val consentState: StateFlow<ConsentUiState>
    val privacyOptionsRequired: StateFlow<Boolean>

    suspend fun refreshConsentReadiness()
}

/**
 * UMP consent-readiness coordinator.
 * In Phase 7B (`adsFeatureEnabled = false`), avoids initializing advertising SDKs or requesting IDs.
 */
class DefaultAdConsentManager(
    override val adsFeatureEnabled: Boolean = AdPolicy.DEFAULT_ADS_ENABLED,
) : AdConsentManager {

    private val _consentState = MutableStateFlow(
        if (adsFeatureEnabled) ConsentUiState.UNKNOWN else ConsentUiState.DISABLED_PHASE_7B,
    )
    override val consentState: StateFlow<ConsentUiState> = _consentState.asStateFlow()

    private val _privacyOptionsRequired = MutableStateFlow(false)
    override val privacyOptionsRequired: StateFlow<Boolean> = _privacyOptionsRequired.asStateFlow()

    override suspend fun refreshConsentReadiness() {
        if (!adsFeatureEnabled) {
            _consentState.update { ConsentUiState.DISABLED_PHASE_7B }
            _privacyOptionsRequired.update { false }
            return
        }
        // Phase 7C will query Google User Messaging Platform (UMP) ConsentInformation here.
        _consentState.update { ConsentUiState.REQUIRED }
    }
}
