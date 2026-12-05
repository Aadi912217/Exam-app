package com.azanahmed.cadreprep.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserExamPreference
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(
    directoryRepository: DirectoryRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val authorities = directoryRepository.getAllAuthorities()

    val uiState: StateFlow<SettingsUiState> = preferencesRepository.userPreferences
        .map { prefs ->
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
            )
        }
        .stateIn(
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
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SettingsViewModel(directoryRepository, preferencesRepository) as T
        }
    }
}
