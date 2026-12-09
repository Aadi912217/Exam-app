package com.azanahmed.cadreprep.core.datastore

import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserPreferences
import kotlinx.coroutines.flow.Flow

interface PreferencesRepository {
    val userPreferences: Flow<UserPreferences>

    suspend fun completeOnboarding(
        selectedExamIds: Set<String>,
        dailyQuestionTarget: Int,
    )

    suspend fun setOnboardingCompleted(completed: Boolean)

    suspend fun updateSelectedExamIds(selectedExamIds: Set<String>)

    suspend fun toggleExamSelection(examId: String)

    suspend fun updateDailyQuestionTarget(target: Int)

    suspend fun updateThemeMode(themeMode: ThemeMode)

    suspend fun updateWifiOnlyDownloads(wifiOnly: Boolean)

    suspend fun updateCloudSyncEnabled(enabled: Boolean)

    suspend fun updateAiTutorEnabled(enabled: Boolean)

    suspend fun acceptAiDataConsent(
        version: Int,
        acceptedAtEpochMs: Long,
    )
}
