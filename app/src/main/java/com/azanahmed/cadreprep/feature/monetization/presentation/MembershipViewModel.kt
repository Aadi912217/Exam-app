package com.azanahmed.cadreprep.feature.monetization.presentation

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.ads.AdConsentManager
import com.azanahmed.cadreprep.core.billing.BillingGateway
import com.azanahmed.cadreprep.core.billing.EntitlementRepository
import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MembershipViewModel(
    accountRepository: AccountRepository,
    private val entitlementRepository: EntitlementRepository,
    private val billingGateway: BillingGateway,
    private val adConsentManager: AdConsentManager,
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    init {
        viewModelScope.launch {
            billingGateway.initializeAndRefreshCatalog()
            adConsentManager.refreshConsentReadiness()
        }
    }

    val uiState: StateFlow<MembershipUiState> = combine(
        accountRepository.observeActiveAccountProfile(),
        entitlementRepository.observeActiveEntitlements(),
        billingGateway.state,
        adConsentManager.consentState,
        combine(isRefreshing, statusMessage, errorMessage) { refreshing, status, error ->
            Triple(refreshing, status, error)
        },
    ) { profile: AccountProfile, summary, billing, consent, flags ->
        MembershipUiState(
            isLoading = false,
            isRefreshing = flags.first,
            accountProfile = profile,
            entitlementSummary = summary,
            billingState = billing,
            adsFeatureEnabled = adConsentManager.adsFeatureEnabled,
            consentState = consent,
            statusMessage = flags.second ?: billing.lastMessage,
            errorMessage = flags.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MembershipUiState(),
    )

    fun refreshEntitlements() {
        if (isRefreshing.value) return
        viewModelScope.launch {
            isRefreshing.value = true
            errorMessage.value = null
            statusMessage.value = null
            val result = entitlementRepository.refreshServerEntitlementsForActiveUser()
            result.fold(
                onSuccess = { summary ->
                    statusMessage.value = if (summary.isSupporterActive) {
                        "Verified supporter entitlement active for this account."
                    } else {
                        "Verified Free Core plan active. All core study tools remain unlocked."
                    }
                },
                onFailure = { err ->
                    errorMessage.value = err.message ?: "Unable to verify cloud entitlements right now."
                },
            )
            isRefreshing.value = false
        }
    }

    fun requestPlanActivation(activity: Activity, productId: String) {
        viewModelScope.launch {
            errorMessage.value = null
            val result = billingGateway.launchPurchaseFlow(activity, productId)
            result.onFailure { err ->
                errorMessage.value = err.message
                    ?: "Purchases are inactive until Play Console SKUs are configured in Phase 7C."
            }
        }
    }

    fun dismissMessages() {
        statusMessage.value = null
        errorMessage.value = null
    }

    companion object {
        fun provideFactory(
            accountRepository: AccountRepository,
            entitlementRepository: EntitlementRepository,
            billingGateway: BillingGateway,
            adConsentManager: AdConsentManager,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MembershipViewModel(
                    accountRepository = accountRepository,
                    entitlementRepository = entitlementRepository,
                    billingGateway = billingGateway,
                    adConsentManager = adConsentManager,
                ) as T
        }
    }
}
