package com.azanahmed.cadreprep.core.datastore

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserPreferences
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : PreferencesRepository {

    override val userPreferences: Flow<UserPreferences> =
        dataStore.data
            .catch { exception ->
                if (exception is IOException || exception is CorruptionException) {
                    Log.w(TAG, "Falling back to default preferences after read error", exception)
                    emit(emptyPreferences())
                } else {
                    throw exception
                }
            }
            .map { prefs ->
                UserPreferences(
                    onboardingCompleted = prefs[KEY_ONBOARDING_COMPLETED] ?: false,
                    selectedExamIds = prefs[KEY_SELECTED_EXAM_IDS]?.filter { it.isNotBlank() }?.toSet()
                        ?: emptySet(),
                    dailyQuestionTarget = DailyStudyGoal.sanitize(prefs[KEY_DAILY_QUESTION_TARGET]),
                    themeMode = ThemeMode.fromStoredValue(prefs[KEY_THEME_MODE]),
                )
            }

    override suspend fun completeOnboarding(
        selectedExamIds: Set<String>,
        dailyQuestionTarget: Int,
    ) {
        val sanitizedTarget = DailyStudyGoal.sanitize(dailyQuestionTarget)
        val cleanIds = selectedExamIds.filter { it.isNotBlank() }.toSet()
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = true
            prefs[KEY_SELECTED_EXAM_IDS] = cleanIds
            prefs[KEY_DAILY_QUESTION_TARGET] = sanitizedTarget
        }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_ONBOARDING_COMPLETED] = completed
        }
    }

    override suspend fun updateSelectedExamIds(selectedExamIds: Set<String>) {
        val cleanIds = selectedExamIds.filter { it.isNotBlank() }.toSet()
        dataStore.edit { prefs ->
            prefs[KEY_SELECTED_EXAM_IDS] = cleanIds
        }
    }

    override suspend fun toggleExamSelection(examId: String) {
        if (examId.isBlank()) return
        dataStore.edit { prefs ->
            val current = prefs[KEY_SELECTED_EXAM_IDS] ?: emptySet()
            prefs[KEY_SELECTED_EXAM_IDS] =
                if (examId in current) current - examId else current + examId
        }
    }

    override suspend fun updateDailyQuestionTarget(target: Int) {
        val sanitized = DailyStudyGoal.sanitize(target)
        dataStore.edit { prefs ->
            prefs[KEY_DAILY_QUESTION_TARGET] = sanitized
        }
    }

    override suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.name
        }
    }

    companion object {
        private const val TAG = "CadrePrepPrefs"
        private const val DATASTORE_FILE_NAME = "cadreprep_user_preferences.preferences_pb"

        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_SELECTED_EXAM_IDS = stringSetPreferencesKey("selected_exam_ids")
        val KEY_DAILY_QUESTION_TARGET = intPreferencesKey("daily_question_target")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")

        fun createDataStore(
            context: Context,
            scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler {
                    Log.w(TAG, "Corrupted DataStore preferences detected; resetting to empty defaults")
                    emptyPreferences()
                },
                scope = scope,
                produceFile = { context.applicationContext.preferencesDataStoreFile(DATASTORE_FILE_NAME) },
            )
    }
}
