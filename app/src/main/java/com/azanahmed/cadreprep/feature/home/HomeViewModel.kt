package com.azanahmed.cadreprep.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
    practiceRepository: PracticeRepository,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        directoryRepository.observeSubjects(),
        preferencesRepository.userPreferences,
        practiceRepository.observeInProgressSession(),
        practiceRepository.observeTodayAnsweredCount(),
        practiceRepository.observeAvailableQuestionCount(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val authorities = values[0] as List<com.azanahmed.cadreprep.core.model.ExaminationAuthority>
        @Suppress("UNCHECKED_CAST")
        val subjects = values[1] as List<com.azanahmed.cadreprep.core.model.Subject>
        val prefs = values[2] as com.azanahmed.cadreprep.core.model.UserPreferences
        val inProgressSession = values[3] as com.azanahmed.cadreprep.core.model.PracticeSession?
        val todayAnsweredCount = values[4] as Int
        val availableQuestionCount = values[5] as Int

        val selected = authorities.filter { it.id in prefs.selectedExamIds }
        HomeUiState(
            isLoading = false,
            selectedAuthorities = selected,
            allAuthorities = authorities,
            coreSubjects = subjects.map { it.name },
            dailyQuestionTarget = prefs.dailyQuestionTarget,
            todayAnsweredCount = todayAnsweredCount,
            inProgressSession = inProgressSession,
            availableQuestionCount = availableQuestionCount,
            isDebugContentAllowed = isDebugContentAllowed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(isLoading = true, isDebugContentAllowed = isDebugContentAllowed),
    )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            practiceRepository: PracticeRepository,
            isDebugContentAllowed: Boolean,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    practiceRepository = practiceRepository,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}
