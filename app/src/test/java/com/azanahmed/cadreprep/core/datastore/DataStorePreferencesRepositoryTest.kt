package com.azanahmed.cadreprep.core.datastore

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ThemeMode
import java.io.File
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class DataStorePreferencesRepositoryTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createRepository(scope: TestScope): Pair<DataStorePreferencesRepository, androidx.datastore.core.DataStore<androidx.datastore.preferences.core.Preferences>> {
        val file = File(tempFolder.newFolder(), "test_prefs.preferences_pb")
        val dataStore = PreferenceDataStoreFactory.create(
            corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
            scope = scope.backgroundScope,
            produceFile = { file },
        )
        return DataStorePreferencesRepository(dataStore) to dataStore
    }

    @Test
    fun `initial preferences expose safe defaults`() = runTest(UnconfinedTestDispatcher()) {
        val (repository, _) = createRepository(this)
        val initial = repository.userPreferences.first()

        assertFalse(initial.onboardingCompleted)
        assertTrue(initial.selectedExamIds.isEmpty())
        assertEquals(DailyStudyGoal.DEFAULT_TARGET, initial.dailyQuestionTarget)
        assertEquals(ThemeMode.SYSTEM, initial.themeMode)
    }

    @Test
    fun `completeOnboarding persists flag selected exams and daily target`() =
        runTest(UnconfinedTestDispatcher()) {
            val (repository, _) = createRepository(this)

            repository.completeOnboarding(
                selectedExamIds = setOf("fpsc", "gb_recruitment"),
                dailyQuestionTarget = 30,
            )

            val saved = repository.userPreferences.first()
            assertTrue(saved.onboardingCompleted)
            assertEquals(setOf("fpsc", "gb_recruitment"), saved.selectedExamIds)
            assertEquals(30, saved.dailyQuestionTarget)
        }

    @Test
    fun `toggleExamSelection and updateThemeMode and updateDailyQuestionTarget persist`() =
        runTest(UnconfinedTestDispatcher()) {
            val (repository, _) = createRepository(this)

            repository.toggleExamSelection("ppsc")
            repository.toggleExamSelection("etea")
            repository.toggleExamSelection("ppsc")
            repository.updateDailyQuestionTarget(50)
            repository.updateThemeMode(ThemeMode.DARK)

            val updated = repository.userPreferences.first()
            assertEquals(setOf("etea"), updated.selectedExamIds)
            assertEquals(50, updated.dailyQuestionTarget)
            assertEquals(ThemeMode.DARK, updated.themeMode)
        }

    @Test
    fun `corrupted or invalid stored values fall back gracefully`() =
        runTest(UnconfinedTestDispatcher()) {
            val (repository, dataStore) = createRepository(this)

            dataStore.edit { prefs ->
                prefs[intPreferencesKey("daily_question_target")] = 999
                prefs[stringPreferencesKey("theme_mode")] = "NON_EXISTENT_THEME"
            }

            val sanitized = repository.userPreferences.first()
            assertEquals(DailyStudyGoal.DEFAULT_TARGET, sanitized.dailyQuestionTarget)
            assertEquals(ThemeMode.SYSTEM, sanitized.themeMode)
        }
}
