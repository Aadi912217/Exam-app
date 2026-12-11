package com.azanahmed.cadreprep.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.billing.EntitlementRepository
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.ContentPackSummary
import com.azanahmed.cadreprep.core.model.EntitlementSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.SyncStatusSummary
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserExamPreference
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.core.sync.SyncRepository
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import com.azanahmed.cadreprep.feature.ai.domain.ManageSavedAiArtifactsUseCase
import com.azanahmed.cadreprep.feature.packs.data.ContentPackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    directoryRepository: DirectoryRepository,
    private val preferencesRepository: PreferencesRepository,
    accountRepository: AccountRepository,
    syncRepository: SyncRepository,
    contentPackRepository: ContentPackRepository,
    entitlementRepository: EntitlementRepository,
    private val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
    private val clock: AppClock,
) : ViewModel() {

    private val showDisclosureDialog = MutableStateFlow(false)
    private val aiStatusMessage = MutableStateFlow<String?>(null)
    private val activeLegalDialog = MutableStateFlow<SettingsLegalDialog?>(null)

    private val aiArtifactCountsFlow = combine(
        manageSavedAiArtifactsUseCase.observeStudyPlans(),
        manageSavedAiArtifactsUseCase.observeStudyMaterials(),
    ) { plans, notes ->
        plans.size to notes.size
    }

    private val coreSettingsFlow = combine(
        directoryRepository.observeAllAuthorities(),
        preferencesRepository.userPreferences,
        accountRepository.observeActiveAccountProfile(),
        syncRepository.observeActiveSyncStatus(),
        contentPackRepository.observePacks(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        CoreSettingsSnapshot(
            authorities = values[0] as List<ExaminationAuthority>,
            prefs = values[1] as UserPreferences,
            profile = values[2] as AccountProfile,
            syncStatus = values[3] as SyncStatusSummary,
            installedPacksCount = (values[4] as List<ContentPackSummary>).count { it.isInstalled },
        )
    }

    private val aiStatusPairFlow = combine(
        showDisclosureDialog,
        aiStatusMessage,
        activeLegalDialog,
    ) { showDisclosure, message, legalDialog ->
        Triple(showDisclosure, message, legalDialog)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        coreSettingsFlow,
        entitlementRepository.observeActiveEntitlements(),
        aiArtifactCountsFlow,
        aiStatusPairFlow,
    ) { core, entitlementSummary: EntitlementSummary, counts, statusTuple ->
        SettingsUiState(
            themeMode = core.prefs.themeMode,
            dailyQuestionTarget = core.prefs.dailyQuestionTarget,
            examPreferences = core.authorities.map { authority ->
                UserExamPreference(
                    authorityId = authority.id,
                    displayTitle = authority.shortName,
                    subtitle = authority.fullName,
                    isSelected = authority.id in core.prefs.selectedExamIds,
                )
            },
            accountProfile = core.profile,
            syncStatus = core.syncStatus,
            installedPacksCount = core.installedPacksCount,
            activeEntitlementTier = entitlementSummary.activeTier,
            aiTutorEnabled = core.prefs.aiTutorEnabled,
            aiDataUseConsentAccepted = core.prefs.aiDataUseConsentAccepted,
            savedAiPlansCount = counts.first,
            savedAiMaterialsCount = counts.second,
            showAiDisclosureDialog = statusTuple.first,
            aiStatusMessage = statusTuple.second,
            activeLegalDialog = statusTuple.third,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.updateThemeMode(themeMode)
        }
    }

    fun setDailyQuestionTarget(target: Int) {
        viewModelScope.launch {
            preferencesRepository.updateDailyQuestionTarget(target)
        }
    }

    fun toggleExamSelection(authorityId: String) {
        viewModelScope.launch {
            preferencesRepository.toggleExamSelection(authorityId)
        }
    }

    fun setAiTutorEnabled(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.updateAiTutorEnabled(enabled)
            aiStatusMessage.value = if (enabled) {
                "AI Study Assistant enabled."
            } else {
                "AI Study Assistant turned off. Offline practice, mocks, and analytics remain available."
            }
        }
    }

    fun openAiDisclosureDialog() {
        showDisclosureDialog.value = true
    }

    fun dismissAiDisclosureDialog() {
        showDisclosureDialog.value = false
    }

    fun acceptAiConsentFromSettings() {
        viewModelScope.launch {
            preferencesRepository.acceptAiDataConsent(
                version = AiPolicyConstants.CURRENT_CONSENT_VERSION,
                acceptedAtEpochMs = clock.nowEpochMs(),
            )
            showDisclosureDialog.value = false
            aiStatusMessage.value = "AI Data Notice accepted."
        }
    }

    fun clearSavedStudyPlans() {
        viewModelScope.launch {
            manageSavedAiArtifactsUseCase.clearStudyPlans()
            aiStatusMessage.value = "Cleared all saved AI study plans from this device."
        }
    }

    fun clearSavedStudyMaterials() {
        viewModelScope.launch {
            manageSavedAiArtifactsUseCase.clearStudyMaterials()
            aiStatusMessage.value = "Cleared all saved AI study notes from this device."
        }
    }

    fun openLegalDialog(dialog: SettingsLegalDialog) {
        activeLegalDialog.value = dialog
    }

    fun dismissLegalDialog() {
        activeLegalDialog.value = null
    }

    private data class CoreSettingsSnapshot(
        val authorities: List<ExaminationAuthority>,
        val prefs: UserPreferences,
        val profile: AccountProfile,
        val syncStatus: SyncStatusSummary,
        val installedPacksCount: Int,
    )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            accountRepository: AccountRepository,
            syncRepository: SyncRepository,
            contentPackRepository: ContentPackRepository,
            entitlementRepository: EntitlementRepository,
            manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
            clock: AppClock,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    accountRepository = accountRepository,
                    syncRepository = syncRepository,
                    contentPackRepository = contentPackRepository,
                    entitlementRepository = entitlementRepository,
                    manageSavedAiArtifactsUseCase = manageSavedAiArtifactsUseCase,
                    clock = clock,
                ) as T
        }
    }
}
