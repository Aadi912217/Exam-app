package com.azanahmed.cadreprep.feature.monetization.presentation

import com.azanahmed.cadreprep.core.billing.BillingGatewayState
import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.ConsentUiState
import com.azanahmed.cadreprep.core.model.EntitlementSummary

data class MembershipUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val accountProfile: AccountProfile = AccountProfile(),
    val entitlementSummary: EntitlementSummary = EntitlementSummary(),
    val billingState: BillingGatewayState = BillingGatewayState(),
    val adsFeatureEnabled: Boolean = false,
    val consentState: ConsentUiState = ConsentUiState.DISABLED_PHASE_7B,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)
