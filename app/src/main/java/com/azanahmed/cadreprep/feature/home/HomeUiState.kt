package com.azanahmed.cadreprep.feature.home

import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.SyncStatusSummary
import com.azanahmed.cadreprep.feature.analytics.domain.HomeProgressSummary
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendedPractice
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSummary
import com.azanahmed.cadreprep.feature.dailychallenge.domain.StreakSummary
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt

data class HomeUiState(
    val isLoading: Boolean = true,
    val selectedAuthorities: List<ExaminationAuthority> = emptyList(),
    val allAuthorities: List<ExaminationAuthority> = emptyList(),
    val coreSubjects: List<String> = emptyList(),
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
    val todayAnsweredCount: Int = 0,
    val inProgressSession: PracticeSession? = null,
    val availableQuestionCount: Int = 0,
    val activeMockAttempt: MockExamAttempt? = null,
    val latestSubmittedMock: MockExamAttempt? = null,
    val latestCompletedPractice: PracticeSession? = null,
    val dailyChallenge: DailyChallengeSummary? = null,
    val streak: StreakSummary = StreakSummary(),
    val progressSummary: HomeProgressSummary = HomeProgressSummary(),
    val recommendedPractice: RecommendedPractice? = null,
    val accountProfile: AccountProfile = AccountProfile(),
    val syncStatus: SyncStatusSummary = SyncStatusSummary(),
    val installedPacksCount: Int = 0,
    val isDebugContentAllowed: Boolean = false,
)
