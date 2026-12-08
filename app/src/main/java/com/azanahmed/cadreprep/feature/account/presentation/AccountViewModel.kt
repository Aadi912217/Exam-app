package com.azanahmed.cadreprep.feature.account.presentation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.firebase.FirebaseEnvironment
import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.FirebaseAvailability
import com.azanahmed.cadreprep.core.model.MergeChoice
import com.azanahmed.cadreprep.core.model.PendingGuestMergePrompt
import com.azanahmed.cadreprep.core.model.SyncStatusSummary
import com.azanahmed.cadreprep.core.sync.SyncOrchestrator
import com.azanahmed.cadreprep.core.sync.SyncRepository
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import com.azanahmed.cadreprep.feature.account.data.SignInFlowOutcome
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountUiState(
    val isLoading: Boolean = true,
    val profile: AccountProfile = AccountProfile(),
    val syncStatus: SyncStatusSummary = SyncStatusSummary(),
    val firebaseAvailability: FirebaseAvailability = FirebaseAvailability.UNCONFIGURED,
    val isGoogleAuthConfigured: Boolean = false,
    val pendingMergePrompt: PendingGuestMergePrompt? = null,
    val isSigningIn: Boolean = false,
    val isSyncingManual: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val showDeleteConfirmStep1: Boolean = false,
    val showDeleteConfirmStep2: Boolean = false,
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
)

private data class AccountMutableOverlay(
    val isSigningIn: Boolean = false,
    val isSyncingManual: Boolean = false,
    val isDeletingAccount: Boolean = false,
    val showDeleteConfirmStep1: Boolean = false,
    val showDeleteConfirmStep2: Boolean = false,
    val statusBannerMessage: String? = null,
    val errorMessage: String? = null,
)

class AccountViewModel(
    private val accountRepository: AccountRepository,
    private val syncRepository: SyncRepository,
    private val syncOrchestrator: SyncOrchestrator,
    private val preferencesRepository: PreferencesRepository,
    private val firebaseEnvironment: FirebaseEnvironment,
) : ViewModel() {

    private val overlay = MutableStateFlow(AccountMutableOverlay())

    val uiState: StateFlow<AccountUiState> = combine(
        accountRepository.observeActiveAccountProfile(),
        syncRepository.observeActiveSyncStatus(),
        accountRepository.pendingMergePrompt,
        overlay,
    ) { profile, syncStatus, mergePrompt, uiOverlay ->
        AccountUiState(
            isLoading = false,
            profile = profile,
            syncStatus = syncStatus,
            firebaseAvailability = firebaseEnvironment.availability,
            isGoogleAuthConfigured = accountRepository.isGoogleAuthConfigured,
            pendingMergePrompt = mergePrompt,
            isSigningIn = uiOverlay.isSigningIn,
            isSyncingManual = uiOverlay.isSyncingManual,
            isDeletingAccount = uiOverlay.isDeletingAccount,
            showDeleteConfirmStep1 = uiOverlay.showDeleteConfirmStep1,
            showDeleteConfirmStep2 = uiOverlay.showDeleteConfirmStep2,
            statusBannerMessage = uiOverlay.statusBannerMessage,
            errorMessage = uiOverlay.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountUiState(
            isLoading = true,
            firebaseAvailability = firebaseEnvironment.availability,
            isGoogleAuthConfigured = accountRepository.isGoogleAuthConfigured,
        ),
    )

    fun startGoogleSignIn(context: Context) {
        val activityContext = findActivityOrSelf(context)
        overlay.update {
            it.copy(isSigningIn = true, statusBannerMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            when (val outcome = accountRepository.beginGoogleSignIn(activityContext)) {
                is SignInFlowOutcome.SignedIn -> {
                    overlay.update {
                        it.copy(
                            isSigningIn = false,
                            statusBannerMessage = "Signed in as ${outcome.profile.displayLabel}. Cloud sync ready.",
                        )
                    }
                }
                is SignInFlowOutcome.MergeConsentRequired -> {
                    overlay.update { it.copy(isSigningIn = false) }
                }
                SignInFlowOutcome.Cancelled -> {
                    overlay.update {
                        it.copy(
                            isSigningIn = false,
                            statusBannerMessage = "Google Sign-In cancelled. Staying in Guest Mode.",
                        )
                    }
                }
                is SignInFlowOutcome.Failed -> {
                    overlay.update {
                        it.copy(
                            isSigningIn = false,
                            errorMessage = outcome.message,
                        )
                    }
                }
            }
        }
    }

    fun resolvePendingMerge(choice: MergeChoice, context: Context?) {
        val targetContext = context?.let { findActivityOrSelf(it) }
        overlay.update {
            it.copy(isSigningIn = true, statusBannerMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            val result = accountRepository.resolvePendingGuestMerge(
                choice = choice,
                activityContext = targetContext,
            )
            if (result.isSuccess) {
                val report = result.getOrNull()
                val msg = when (choice) {
                    MergeChoice.CANCEL -> "Sign-in cancelled. Continuing in Guest Mode."
                    MergeChoice.SIGN_IN_FRESH_NO_MERGE -> "Signed in with an independent account workspace."
                    MergeChoice.MERGE_GUEST_DATA -> {
                        if (report == null) {
                            "Account linked."
                        } else {
                            val mergedItems = report.mergedAttemptEventsCount +
                                report.mergedBookmarksCount +
                                report.mergedSessionsCount +
                                report.mergedMockAttemptsCount +
                                report.mergedDailyChallengesCount
                            val devNote = if (report.skippedDevItemsCount > 0) {
                                " (${report.skippedDevItemsCount} development sample item(s) kept local-only.)"
                            } else {
                                ""
                            }
                            "Merged $mergedItems verified progress item(s) into your Google account.$devNote"
                        }
                    }
                }
                overlay.update { it.copy(isSigningIn = false, statusBannerMessage = msg) }
            } else {
                overlay.update {
                    it.copy(
                        isSigningIn = false,
                        errorMessage = result.exceptionOrNull()?.message
                            ?: "Unable to complete account merge.",
                    )
                }
            }
        }
    }

    fun syncNow() {
        overlay.update {
            it.copy(isSyncingManual = true, statusBannerMessage = null, errorMessage = null)
        }
        viewModelScope.launch {
            val result = syncOrchestrator.triggerImmediateSync(forceRetryFailed = true)
            if (result.isSuccess) {
                val summary = result.getOrThrow()
                val message = summary.skippedReason ?: buildString {
                    append("Sync completed: ")
                    append("${summary.pushedSucceededCount} uploaded, ")
                    append("${summary.pulledRecordsCount} updated from cloud.")
                    if (summary.pushedFailedPermanentCount > 0) {
                        append(" ${summary.pushedFailedPermanentCount} blocked item(s) kept local.")
                    }
                }
                overlay.update { it.copy(isSyncingManual = false, statusBannerMessage = message) }
            } else {
                overlay.update {
                    it.copy(
                        isSyncingManual = false,
                        errorMessage = result.exceptionOrNull()?.message ?: "Cloud sync failed.",
                    )
                }
            }
        }
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateCloudSyncEnabled(enabled)
            if (enabled) {
                syncOrchestrator.requestBackgroundSync(uiState.value.profile.ownerId)
            }
        }
    }

    fun setWifiOnlyDownloads(wifiOnly: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateWifiOnlyDownloads(wifiOnly)
        }
    }

    fun signOut(context: Context?) {
        val targetContext = context?.let { findActivityOrSelf(it) }
        viewModelScope.launch {
            accountRepository.signOut(targetContext)
            overlay.update {
                it.copy(
                    statusBannerMessage = "Signed out. Switched back to Local Guest Mode.",
                    errorMessage = null,
                )
            }
        }
    }

    fun requestDeleteStep1() {
        overlay.update {
            it.copy(
                showDeleteConfirmStep1 = true,
                showDeleteConfirmStep2 = false,
                errorMessage = null,
            )
        }
    }

    fun advanceDeleteStep2() {
        overlay.update {
            it.copy(showDeleteConfirmStep1 = false, showDeleteConfirmStep2 = true)
        }
    }

    fun dismissDeleteDialogs() {
        overlay.update {
            it.copy(showDeleteConfirmStep1 = false, showDeleteConfirmStep2 = false)
        }
    }

    fun confirmDeleteAccount(context: Context) {
        val activityContext = findActivityOrSelf(context)
        overlay.update {
            it.copy(
                showDeleteConfirmStep1 = false,
                showDeleteConfirmStep2 = false,
                isDeletingAccount = true,
                statusBannerMessage = null,
                errorMessage = null,
            )
        }
        viewModelScope.launch {
            val result = accountRepository.deleteActiveAccount(activityContext)
            if (result.isSuccess) {
                overlay.update {
                    it.copy(
                        isDeletingAccount = false,
                        statusBannerMessage = "Account and cloud records deleted. Returned to Guest Mode.",
                    )
                }
            } else {
                overlay.update {
                    it.copy(
                        isDeletingAccount = false,
                        errorMessage = result.exceptionOrNull()?.message
                            ?: "Unable to delete account right now.",
                    )
                }
            }
        }
    }

    fun dismissMessages() {
        overlay.update { it.copy(statusBannerMessage = null, errorMessage = null) }
    }

    private fun findActivityOrSelf(context: Context): Context {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return context
    }

    companion object {
        fun provideFactory(
            accountRepository: AccountRepository,
            syncRepository: SyncRepository,
            syncOrchestrator: SyncOrchestrator,
            preferencesRepository: PreferencesRepository,
            firebaseEnvironment: FirebaseEnvironment,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = AccountViewModel(
                accountRepository = accountRepository,
                syncRepository = syncRepository,
                syncOrchestrator = syncOrchestrator,
                preferencesRepository = preferencesRepository,
                firebaseEnvironment = firebaseEnvironment,
            ) as T
        }
    }
}
