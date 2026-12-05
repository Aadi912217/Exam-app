package com.azanahmed.cadreprep.feature.settings

import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserExamPreference

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
    val examPreferences: List<UserExamPreference> = emptyList(),
)
