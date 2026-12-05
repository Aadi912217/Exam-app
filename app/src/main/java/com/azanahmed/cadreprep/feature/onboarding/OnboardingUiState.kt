package com.azanahmed.cadreprep.feature.onboarding

import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.UserExamPreference

data class OnboardingUiState(
    val step: Int = 0,
    val availableExams: List<UserExamPreference> = emptyList(),
    val selectedExamIds: Set<String> = emptySet(),
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
    val isSubmitting: Boolean = false,
) {
    val totalSteps: Int = 3
}
