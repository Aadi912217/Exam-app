package com.azanahmed.cadreprep.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserExamPreference
import com.azanahmed.cadreprep.core.sync.SyncRepository
import com.azanahmed.cadreprep.feature.account.data.AccountRepository
import com.azanahmed.cadreprep.feature.packs.data.ContentPackRepository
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
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        preferencesRepository.userPreferences,
        accountRepository.observeActiveAccountProfile(),
        syncRepository.observeActiveSyncStatus(),
        contentPackRepository.observePacks(),
    ) { authorities, prefs, profile, syncStatus, packs ->
        SettingsUiState(
            themeMode = prefs.themeMode,
            dailyQuestionTarget = prefs.dailyQuestionTarget,
            examPreferences = authorities.map { authority ->
                UserExamPreference(
                    authorityId = authority.id,
                    displayTitle = authority.shortName,
                    subtitle = authority.fullName,
                    isSelected = authority.id in prefs.selectedExamIds,
                )
            },
            accountProfile = profile,
            syncStatus = syncStatus,
            installedPacksCount = packs.count { it.isInstalled },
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

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            accountRepository: AccountRepository,
            syncRepository: SyncRepository,
            contentPackRepository: ContentPackRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    accountRepository = accountRepository,
                    syncRepository = syncRepository,
                    contentPackRepository = contentPackRepository,
                ) as T
        }
    }
}
