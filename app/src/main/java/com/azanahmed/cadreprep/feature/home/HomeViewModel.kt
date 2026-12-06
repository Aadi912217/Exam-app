package com.azanahmed.cadreprep.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.feature.mockexam.domain.AutoSubmitExpiredAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.RestoreActiveMockAttemptUseCase
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HomeViewModel(
    directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
    practiceRepository: PracticeRepository,
    mockAttemptRepository: MockAttemptRepository,
    private val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
    private val restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    init {
        viewModelScope.launch {
            autoSubmitExpiredAttemptUseCase.sweepExpiredAttempts()
        }
    }

    val uiState: StateFlow<HomeUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        directoryRepository.observeSubjects(),
        preferencesRepository.userPreferences,
        practiceRepository.observeInProgressSession(),
        practiceRepository.observeTodayAnsweredCount(),
        practiceRepository.observeAvailableQuestionCount(),
        mockAttemptRepository.observeActiveInProgressAttempt(),
        mockAttemptRepository.observeLatestSubmittedAttempt(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val authorities = values[0] as List<ExaminationAuthority>
        @Suppress("UNCHECKED_CAST")
        val subjects = values[1] as List<Subject>
        val prefs = values[2] as UserPreferences
        val inProgressSession = values[3] as PracticeSession?
        val todayAnsweredCount = values[4] as Int
        val availableQuestionCount = values[5] as Int
        val rawActiveMock = values[6] as MockExamAttempt?
        val latestSubmittedMock = values[7] as MockExamAttempt?

        val validActiveMock = restoreActiveMockAttemptUseCase.checkAndSweepIfExpired(rawActiveMock)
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
            activeMockAttempt = validActiveMock,
            latestSubmittedMock = latestSubmittedMock,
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
            mockAttemptRepository: MockAttemptRepository,
            autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
            restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase,
            isDebugContentAllowed: Boolean,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    practiceRepository = practiceRepository,
                    mockAttemptRepository = mockAttemptRepository,
                    autoSubmitExpiredAttemptUseCase = autoSubmitExpiredAttemptUseCase,
                    restoreActiveMockAttemptUseCase = restoreActiveMockAttemptUseCase,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}
