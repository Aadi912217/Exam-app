package com.azanahmed.cadreprep.feature.home

import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.PracticeSession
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
    val isDebugContentAllowed: Boolean = false,
)
