package com.azanahmed.cadreprep.core.model

data class UserExamPreference(
    val authorityId: String,
    val displayTitle: String,
    val subtitle: String,
    val isSelected: Boolean,
)

data class UserPreferences(
    val onboardingCompleted: Boolean = false,
    val selectedExamIds: Set<String> = emptySet(),
    val dailyQuestionTarget: Int = DailyStudyGoal.DEFAULT_TARGET,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val wifiOnlyDownloads: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val aiTutorEnabled: Boolean = true,
    val aiDataUseConsentAccepted: Boolean = false,
    val aiConsentVersionAccepted: Int = 0,
    val aiConsentAcceptedEpochMs: Long? = null,
)
