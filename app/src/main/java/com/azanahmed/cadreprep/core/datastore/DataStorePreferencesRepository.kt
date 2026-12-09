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
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.SystemAppClock
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

@OptIn(ExperimentalCoroutinesApi::class)
class DataStorePreferencesRepository(
    private val dataStore: DataStore<Preferences>,
    private val accountDao: AccountDao? = null,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
    private val clock: AppClock? = null,
) : PreferencesRepository {

    private val rawDataStoreFlow: Flow<Preferences> = dataStore.data
        .catch { exception ->
            if (exception is IOException || exception is CorruptionException) {
                Log.w(TAG, "Falling back to default preferences after read error", exception)
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }

    override val userPreferences: Flow<UserPreferences> =
        if (accountDao == null || activeOwnerProvider == null) {
            rawDataStoreFlow.map { prefs -> prefs.toLegacyUserPreferences() }
        } else {
            flow {
                activeOwnerProvider.ensureInitialized()
                emit(Unit)
            }.flatMapLatest {
                activeOwnerProvider.activeOwnerId.flatMapLatest { ownerId ->
                    combine(
                        accountDao.observePreferences(ownerId),
                        rawDataStoreFlow,
                    ) { entity, prefs ->
                        val themeMode = ThemeMode.fromStoredValue(prefs[KEY_THEME_MODE])
                        val wifiOnly = entity?.wifiOnlyDownloads ?: (prefs[KEY_WIFI_ONLY_DOWNLOADS] ?: true)
                        val cloudSync = entity?.cloudSyncEnabled ?: (prefs[KEY_CLOUD_SYNC_ENABLED] ?: true)
                        val aiTutorEnabled = prefs[KEY_AI_TUTOR_ENABLED] ?: true
                        val aiConsentAccepted = prefs[KEY_AI_DATA_CONSENT_ACCEPTED] ?: false
                        val aiConsentVersion = prefs[KEY_AI_CONSENT_VERSION] ?: 0
                        val aiConsentEpochMs = prefs[KEY_AI_CONSENT_EPOCH_MS]
                        if (entity != null) {
                            UserPreferences(
                                onboardingCompleted = entity.onboardingCompleted,
                                selectedExamIds = entity.selectedExamIdsCsv
                                    .split(',')
                                    .filter { it.isNotBlank() }
                                    .toSet(),
                                dailyQuestionTarget = DailyStudyGoal.sanitize(entity.dailyQuestionTarget),
                                themeMode = themeMode,
                                wifiOnlyDownloads = wifiOnly,
                                cloudSyncEnabled = cloudSync,
                                aiTutorEnabled = aiTutorEnabled,
                                aiDataUseConsentAccepted = aiConsentAccepted,
                                aiConsentVersionAccepted = aiConsentVersion,
                                aiConsentAcceptedEpochMs = aiConsentEpochMs,
                            )
                        } else if (OwnerScope.isGuest(ownerId)) {
                            prefs.toLegacyUserPreferences()
                        } else {
                            UserPreferences(
                                onboardingCompleted = false,
                                selectedExamIds = emptySet(),
                                dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
                                themeMode = themeMode,
                                wifiOnlyDownloads = wifiOnly,
                                cloudSyncEnabled = cloudSync,
                                aiTutorEnabled = aiTutorEnabled,
                                aiDataUseConsentAccepted = aiConsentAccepted,
                                aiConsentVersionAccepted = aiConsentVersion,
                                aiConsentAcceptedEpochMs = aiConsentEpochMs,
                            )
                        }
                    }
                }
            }
        }

    override suspend fun completeOnboarding(
        selectedExamIds: Set<String>,
        dailyQuestionTarget: Int,
    ) {
        val sanitizedTarget = DailyStudyGoal.sanitize(dailyQuestionTarget)
        val cleanIds = selectedExamIds.filter { it.isNotBlank() }.toSet()
        editOwnerScopedPreferences(
            mutateDataStore = { prefs ->
                prefs[KEY_ONBOARDING_COMPLETED] = true
                prefs[KEY_SELECTED_EXAM_IDS] = cleanIds
                prefs[KEY_DAILY_QUESTION_TARGET] = sanitizedTarget
            },
            mutateEntity = { existing, now ->
                existing.copy(
                    onboardingCompleted = true,
                    selectedExamIdsCsv = cleanIds.sorted().joinToString(","),
                    dailyQuestionTarget = sanitizedTarget,
                    updatedAtEpochMs = now,
                )
            },
        )
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        editOwnerScopedPreferences(
            mutateDataStore = { prefs -> prefs[KEY_ONBOARDING_COMPLETED] = completed },
            mutateEntity = { existing, now ->
                existing.copy(onboardingCompleted = completed, updatedAtEpochMs = now)
            },
        )
    }

    override suspend fun updateSelectedExamIds(selectedExamIds: Set<String>) {
        val cleanIds = selectedExamIds.filter { it.isNotBlank() }.toSet()
        editOwnerScopedPreferences(
            mutateDataStore = { prefs -> prefs[KEY_SELECTED_EXAM_IDS] = cleanIds },
            mutateEntity = { existing, now ->
                existing.copy(
                    selectedExamIdsCsv = cleanIds.sorted().joinToString(","),
                    updatedAtEpochMs = now,
                )
            },
        )
    }

    override suspend fun toggleExamSelection(examId: String) {
        if (examId.isBlank()) return
        editOwnerScopedPreferences(
            mutateDataStore = { prefs ->
                val current = prefs[KEY_SELECTED_EXAM_IDS] ?: emptySet()
                prefs[KEY_SELECTED_EXAM_IDS] =
                    if (examId in current) current - examId else current + examId
            },
            mutateEntity = { existing, now ->
                val current = existing.selectedExamIdsCsv
                    .split(',')
                    .filter { it.isNotBlank() }
                    .toSet()
                val updated = if (examId in current) current - examId else current + examId
                existing.copy(
                    selectedExamIdsCsv = updated.sorted().joinToString(","),
                    updatedAtEpochMs = now,
                )
            },
        )
    }

    override suspend fun updateDailyQuestionTarget(target: Int) {
        val sanitized = DailyStudyGoal.sanitize(target)
        editOwnerScopedPreferences(
            mutateDataStore = { prefs -> prefs[KEY_DAILY_QUESTION_TARGET] = sanitized },
            mutateEntity = { existing, now ->
                existing.copy(dailyQuestionTarget = sanitized, updatedAtEpochMs = now)
            },
        )
    }

    override suspend fun updateThemeMode(themeMode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.name
        }
    }

    override suspend fun updateWifiOnlyDownloads(wifiOnly: Boolean) {
        editOwnerScopedPreferences(
            mutateDataStore = { prefs -> prefs[KEY_WIFI_ONLY_DOWNLOADS] = wifiOnly },
            mutateEntity = { existing, now ->
                existing.copy(wifiOnlyDownloads = wifiOnly, updatedAtEpochMs = now)
            },
        )
    }

    override suspend fun updateCloudSyncEnabled(enabled: Boolean) {
        editOwnerScopedPreferences(
            mutateDataStore = { prefs -> prefs[KEY_CLOUD_SYNC_ENABLED] = enabled },
            mutateEntity = { existing, now ->
                existing.copy(cloudSyncEnabled = enabled, updatedAtEpochMs = now)
            },
        )
    }

    override suspend fun updateAiTutorEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_AI_TUTOR_ENABLED] = enabled
        }
    }

    override suspend fun acceptAiDataConsent(
        version: Int,
        acceptedAtEpochMs: Long,
    ) {
        dataStore.edit { prefs ->
            prefs[KEY_AI_DATA_CONSENT_ACCEPTED] = true
            prefs[KEY_AI_CONSENT_VERSION] = version
            prefs[KEY_AI_CONSENT_EPOCH_MS] = acceptedAtEpochMs
        }
    }

    private suspend fun editOwnerScopedPreferences(
        mutateDataStore: (androidx.datastore.preferences.core.MutablePreferences) -> Unit,
        mutateEntity: (AccountPreferenceEntity, Long) -> AccountPreferenceEntity,
    ) {
        if (accountDao == null || activeOwnerProvider == null) {
            dataStore.edit { prefs -> mutateDataStore(prefs) }
            return
        }
        val ownerId = activeOwnerProvider.ensureInitialized()
        val now = clock?.nowEpochMs() ?: System.currentTimeMillis()
        if (OwnerScope.isGuest(ownerId)) {
            dataStore.edit { prefs -> mutateDataStore(prefs) }
        }
        val baseEntity = accountDao.getPreferences(ownerId) ?: run {
            if (OwnerScope.isGuest(ownerId)) {
                val legacy = rawDataStoreFlow.first().toLegacyUserPreferences()
                AccountPreferenceEntity(
                    ownerId = ownerId,
                    onboardingCompleted = legacy.onboardingCompleted,
                    selectedExamIdsCsv = legacy.selectedExamIds.sorted().joinToString(","),
                    dailyQuestionTarget = legacy.dailyQuestionTarget,
                    wifiOnlyDownloads = legacy.wifiOnlyDownloads,
                    cloudSyncEnabled = legacy.cloudSyncEnabled,
                    updatedAtEpochMs = now,
                )
            } else {
                val dsPrefs = rawDataStoreFlow.first()
                AccountPreferenceEntity(
                    ownerId = ownerId,
                    onboardingCompleted = false,
                    selectedExamIdsCsv = "",
                    dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
                    wifiOnlyDownloads = dsPrefs[KEY_WIFI_ONLY_DOWNLOADS] ?: true,
                    cloudSyncEnabled = dsPrefs[KEY_CLOUD_SYNC_ENABLED] ?: true,
                    updatedAtEpochMs = now,
                )
            }
        }
        val updatedEntity = mutateEntity(baseEntity, now)
        accountDao.upsertPreferences(updatedEntity)
        syncOutboxWriter?.enqueuePreferences(ownerId, updatedEntity)
    }

    private fun Preferences.toLegacyUserPreferences(): UserPreferences = UserPreferences(
        onboardingCompleted = this[KEY_ONBOARDING_COMPLETED] ?: false,
        selectedExamIds = this[KEY_SELECTED_EXAM_IDS]?.filter { it.isNotBlank() }?.toSet()
            ?: emptySet(),
        dailyQuestionTarget = DailyStudyGoal.sanitize(this[KEY_DAILY_QUESTION_TARGET]),
        themeMode = ThemeMode.fromStoredValue(this[KEY_THEME_MODE]),
        wifiOnlyDownloads = this[KEY_WIFI_ONLY_DOWNLOADS] ?: true,
        cloudSyncEnabled = this[KEY_CLOUD_SYNC_ENABLED] ?: true,
        aiTutorEnabled = this[KEY_AI_TUTOR_ENABLED] ?: true,
        aiDataUseConsentAccepted = this[KEY_AI_DATA_CONSENT_ACCEPTED] ?: false,
        aiConsentVersionAccepted = this[KEY_AI_CONSENT_VERSION] ?: 0,
        aiConsentAcceptedEpochMs = this[KEY_AI_CONSENT_EPOCH_MS],
    )

    companion object {
        private const val TAG = "CadrePrepPrefs"
        private const val DATASTORE_FILE_NAME = "cadreprep_user_preferences.preferences_pb"

        val KEY_ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val KEY_SELECTED_EXAM_IDS = stringSetPreferencesKey("selected_exam_ids")
        val KEY_DAILY_QUESTION_TARGET = intPreferencesKey("daily_question_target")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_WIFI_ONLY_DOWNLOADS = booleanPreferencesKey("wifi_only_downloads")
        val KEY_CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val KEY_AI_TUTOR_ENABLED = booleanPreferencesKey("ai_tutor_enabled")
        val KEY_AI_DATA_CONSENT_ACCEPTED = booleanPreferencesKey("ai_data_consent_accepted")
        val KEY_AI_CONSENT_VERSION = intPreferencesKey("ai_consent_version")
        val KEY_AI_CONSENT_EPOCH_MS = longPreferencesKey("ai_consent_epoch_ms")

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
