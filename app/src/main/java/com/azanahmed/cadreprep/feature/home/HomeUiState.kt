package com.azanahmed.cadreprep.feature.home

import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ExaminationAuthority

data class HomeUiState(
    val isLoading: Boolean = true,
    val selectedAuthorities: List<ExaminationAuthority> = emptyList(),
    val allAuthorities: List<ExaminationAuthority> = emptyList(),
    val coreSubjects: List<String> = emptyList(),
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
)
