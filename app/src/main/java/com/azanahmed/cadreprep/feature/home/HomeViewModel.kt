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
import com.azanahmed.cadreprep.feature.analytics.data.AnalyticsRepository
import com.azanahmed.cadreprep.feature.analytics.domain.HomeProgressSummary
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendedPractice
import com.azanahmed.cadreprep.feature.dailychallenge.data.DailyChallengeRepository
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSummary
import com.azanahmed.cadreprep.feature.dailychallenge.domain.StreakSummary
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
    analyticsRepository: AnalyticsRepository,
    dailyChallengeRepository: DailyChallengeRepository,
    private val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
    private val restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    init {
        viewModelScope.launch {
            autoSubmitExpiredAttemptUseCase.sweepExpiredAttempts()
        }
    }

    private val coreFeed = combine(
        directoryRepository.observeAllAuthorities(),
        directoryRepository.observeSubjects(),
        preferencesRepository.userPreferences,
        practiceRepository.observeAvailableQuestionCount(),
        practiceRepository.observeTodayAnsweredCount(),
    ) { authorities, subjects, prefs, availableCount, todayCount ->
        CoreHomeFeed(
            authorities = authorities,
            subjects = subjects,
            prefs = prefs,
            availableQuestionCount = availableCount,
            todayAnsweredCount = todayCount,
        )
    }

    private val sessionFeed = combine(
        practiceRepository.observeInProgressSession(),
        practiceRepository.observeCompletedSessions(),
        mockAttemptRepository.observeActiveInProgressAttempt(),
        mockAttemptRepository.observeLatestSubmittedAttempt(),
    ) { inProgressPractice, completedSessions, activeMock, latestMock ->
        SessionHomeFeed(
            inProgressPractice = inProgressPractice,
            latestCompletedPractice = completedSessions.firstOrNull(),
            activeMock = activeMock,
            latestSubmittedMock = latestMock,
        )
    }

    private val phase4Feed = combine(
        dailyChallengeRepository.observeTodayChallenge(),
        dailyChallengeRepository.observeStreakSummary(),
        analyticsRepository.observeHomeProgressSummary(),
        analyticsRepository.observeRecommendedPractice(),
    ) { dailyChallenge, streak, progressSummary, recommendation ->
        Phase4HomeFeed(
            dailyChallenge = dailyChallenge,
            streak = streak,
            progressSummary = progressSummary,
            recommendation = recommendation,
        )
    }

    val uiState: StateFlow<HomeUiState> = combine(
        coreFeed,
        sessionFeed,
        phase4Feed,
    ) { core, sessions, phase4 ->
        val validActiveMock = restoreActiveMockAttemptUseCase.checkAndSweepIfExpired(sessions.activeMock)
        val selected = core.authorities.filter { it.id in core.prefs.selectedExamIds }

        HomeUiState(
            isLoading = false,
            selectedAuthorities = selected,
            allAuthorities = core.authorities,
            coreSubjects = core.subjects.map { it.name },
            dailyQuestionTarget = core.prefs.dailyQuestionTarget,
            todayAnsweredCount = core.todayAnsweredCount,
            inProgressSession = sessions.inProgressPractice,
            availableQuestionCount = core.availableQuestionCount,
            activeMockAttempt = validActiveMock,
            latestSubmittedMock = sessions.latestSubmittedMock,
            latestCompletedPractice = sessions.latestCompletedPractice,
            dailyChallenge = phase4.dailyChallenge,
            streak = phase4.streak,
            progressSummary = phase4.progressSummary,
            recommendedPractice = phase4.recommendation,
            isDebugContentAllowed = isDebugContentAllowed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(isLoading = true, isDebugContentAllowed = isDebugContentAllowed),
    )

    private data class CoreHomeFeed(
        val authorities: List<ExaminationAuthority>,
        val subjects: List<Subject>,
        val prefs: UserPreferences,
        val availableQuestionCount: Int,
        val todayAnsweredCount: Int,
    )

    private data class SessionHomeFeed(
        val inProgressPractice: PracticeSession?,
        val latestCompletedPractice: PracticeSession?,
        val activeMock: MockExamAttempt?,
        val latestSubmittedMock: MockExamAttempt?,
    )

    private data class Phase4HomeFeed(
        val dailyChallenge: DailyChallengeSummary?,
        val streak: StreakSummary,
        val progressSummary: HomeProgressSummary,
        val recommendation: RecommendedPractice?,
    )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            practiceRepository: PracticeRepository,
            mockAttemptRepository: MockAttemptRepository,
            analyticsRepository: AnalyticsRepository,
            dailyChallengeRepository: DailyChallengeRepository,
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
                    analyticsRepository = analyticsRepository,
                    dailyChallengeRepository = dailyChallengeRepository,
                    autoSubmitExpiredAttemptUseCase = autoSubmitExpiredAttemptUseCase,
                    restoreActiveMockAttemptUseCase = restoreActiveMockAttemptUseCase,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}
