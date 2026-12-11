package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.ContentPackEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionSnapshotEntity
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.MergeStatus
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {

    @Query("SELECT * FROM local_account_profiles WHERE is_active = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<LocalAccountProfileEntity?>

    @Query("SELECT * FROM local_account_profiles WHERE owner_id = :ownerId")
    fun observeProfile(ownerId: String): Flow<LocalAccountProfileEntity?>

    @Query("SELECT * FROM local_account_profiles WHERE owner_id = :ownerId")
    suspend fun getProfile(ownerId: String): LocalAccountProfileEntity?

    @Query("SELECT * FROM local_account_profiles ORDER BY is_active DESC, updated_at_epoch_ms DESC")
    suspend fun getAllProfiles(): List<LocalAccountProfileEntity>

    @Upsert
    suspend fun upsertProfile(profile: LocalAccountProfileEntity)

    @Query("UPDATE local_account_profiles SET is_active = CASE WHEN owner_id = :activeOwnerId THEN 1 ELSE 0 END")
    suspend fun setActiveOwner(activeOwnerId: String)

    @Query("UPDATE local_account_profiles SET last_synced_epoch_ms = :syncedAtEpochMs, updated_at_epoch_ms = :syncedAtEpochMs WHERE owner_id = :ownerId")
    suspend fun updateLastSynced(ownerId: String, syncedAtEpochMs: Long)

    @Query("DELETE FROM local_account_profiles WHERE owner_id = :ownerId")
    suspend fun deleteProfile(ownerId: String)

    @Query("SELECT * FROM account_preferences WHERE owner_id = :ownerId")
    fun observePreferences(ownerId: String): Flow<AccountPreferenceEntity?>

    @Query("SELECT * FROM account_preferences WHERE owner_id = :ownerId")
    suspend fun getPreferences(ownerId: String): AccountPreferenceEntity?

    @Upsert
    suspend fun upsertPreferences(preferences: AccountPreferenceEntity)

    @Query("DELETE FROM account_preferences WHERE owner_id = :ownerId")
    suspend fun deletePreferences(ownerId: String)
}

@Dao
interface SyncDao {

    @Query("SELECT * FROM sync_state WHERE owner_id = :ownerId")
    fun observeSyncState(ownerId: String): Flow<SyncStateEntity?>

    @Query("SELECT * FROM sync_state WHERE owner_id = :ownerId")
    suspend fun getSyncState(ownerId: String): SyncStateEntity?

    @Upsert
    suspend fun upsertSyncState(state: SyncStateEntity)

    @Query(
        """
        UPDATE sync_state
        SET merge_status = :status,
            merge_source_guest_id = :sourceGuestId,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE owner_id = :ownerId
        """,
    )
    suspend fun updateMergeStatus(
        ownerId: String,
        status: MergeStatus,
        sourceGuestId: String?,
        updatedAtEpochMs: Long,
    )

    @Upsert
    suspend fun upsertPendingOp(op: PendingSyncOpEntity)

    @Upsert
    suspend fun upsertPendingOps(ops: List<PendingSyncOpEntity>)

    @Query(
        """
        SELECT COUNT(*) FROM pending_sync_ops
        WHERE owner_id = :ownerId AND status IN ('PENDING', 'IN_FLIGHT', 'FAILED_RETRYABLE')
        """,
    )
    fun observePendingCount(ownerId: String): Flow<Int>

    @Query(
        """
        SELECT COUNT(*) FROM pending_sync_ops
        WHERE owner_id = :ownerId AND status IN ('FAILED_RETRYABLE', 'FAILED_PERMANENT')
        """,
    )
    fun observeFailedCount(ownerId: String): Flow<Int>

    @Query(
        """
        SELECT * FROM pending_sync_ops
        WHERE owner_id = :ownerId
          AND status IN ('PENDING', 'FAILED_RETRYABLE')
          AND next_retry_at_epoch_ms <= :nowEpochMs
        ORDER BY created_at_epoch_ms ASC
        LIMIT :limit
        """,
    )
    suspend fun getDueOps(ownerId: String, nowEpochMs: Long, limit: Int = 400): List<PendingSyncOpEntity>

    @Query(
        """
        SELECT * FROM pending_sync_ops
        WHERE owner_id = :ownerId
        ORDER BY created_at_epoch_ms ASC
        """,
    )
    suspend fun getAllOpsForOwner(ownerId: String): List<PendingSyncOpEntity>

    @Query("UPDATE pending_sync_ops SET status = :status, updated_at_epoch_ms = :updatedAtEpochMs WHERE op_id IN (:opIds)")
    suspend fun markOpsStatus(opIds: List<String>, status: SyncOpStatus, updatedAtEpochMs: Long)

    @Query("DELETE FROM pending_sync_ops WHERE op_id IN (:opIds)")
    suspend fun deleteOpsByIds(opIds: List<String>)

    @Query("DELETE FROM pending_sync_ops WHERE owner_id = :ownerId AND entity_type = :entityType AND entity_id = :entityId")
    suspend fun deleteOpForEntity(ownerId: String, entityType: SyncEntityType, entityId: String)

    @Query("DELETE FROM pending_sync_ops WHERE owner_id = :ownerId")
    suspend fun deleteAllOpsForOwner(ownerId: String)

    @Query("DELETE FROM sync_state WHERE owner_id = :ownerId")
    suspend fun deleteSyncState(ownerId: String)

    @Query(
        """
        UPDATE pending_sync_ops
        SET status = 'PENDING', next_retry_at_epoch_ms = 0, updated_at_epoch_ms = :nowEpochMs
        WHERE owner_id = :ownerId AND status IN ('FAILED_RETRYABLE', 'IN_FLIGHT')
        """,
    )
    suspend fun resetRetryableOpsNow(ownerId: String, nowEpochMs: Long)
}

@Dao
interface ContentPackDao {

    @Query("SELECT * FROM content_packs ORDER BY is_free DESC, title ASC")
    fun observeAllPacks(): Flow<List<ContentPackEntity>>

    @Query("SELECT * FROM content_packs WHERE pack_id = :packId")
    fun observePack(packId: String): Flow<ContentPackEntity?>

    @Query("SELECT * FROM content_packs WHERE pack_id = :packId")
    suspend fun getPack(packId: String): ContentPackEntity?

    @Query("SELECT * FROM content_packs")
    suspend fun getAllPacks(): List<ContentPackEntity>

    @Upsert
    suspend fun upsertPack(pack: ContentPackEntity)

    @Upsert
    suspend fun upsertPacks(packs: List<ContentPackEntity>)

    @Query(
        """
        UPDATE content_packs
        SET install_state = :state,
            progress_percent = :progressPercent,
            last_error = :lastError,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE pack_id = :packId
        """,
    )
    suspend fun updateInstallProgress(
        packId: String,
        state: ContentPackInstallState,
        progressPercent: Int,
        lastError: String?,
        updatedAtEpochMs: Long,
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertQuestionSnapshots(snapshots: List<QuestionSnapshotEntity>)

    @Query("SELECT * FROM question_snapshots WHERE question_id = :questionId ORDER BY content_version DESC LIMIT 1")
    suspend fun getLatestSnapshot(questionId: String): QuestionSnapshotEntity?

    @Query("SELECT * FROM question_snapshots WHERE question_id = :questionId AND content_version = :contentVersion")
    suspend fun getSnapshot(questionId: String, contentVersion: Int): QuestionSnapshotEntity?
}

@Dao
interface OwnerDataDao {

    @Query("SELECT COUNT(*) FROM practice_sessions WHERE owner_id = :ownerId")
    suspend fun countPracticeSessions(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM mock_exam_attempts WHERE owner_id = :ownerId")
    suspend fun countMockAttempts(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM question_attempt_events WHERE owner_id = :ownerId AND is_development_content = 0")
    suspend fun countSyncableAttemptEvents(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM question_attempt_events WHERE owner_id = :ownerId AND is_development_content = 1")
    suspend fun countDevAttemptEvents(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM bookmarks WHERE owner_id = :ownerId AND is_deleted = 0")
    suspend fun countBookmarks(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM daily_challenges WHERE owner_id = :ownerId AND is_development_content = 0")
    suspend fun countSyncableDailyChallenges(ownerId: String): Int

    @Query("SELECT COUNT(*) FROM question_reports WHERE owner_id = :ownerId")
    suspend fun countReports(ownerId: String): Int

    @Query("UPDATE practice_sessions SET owner_id = :targetOwnerId, updated_at_epoch_ms = :nowEpochMs WHERE owner_id = :sourceOwnerId")
    suspend fun reassignPracticeSessions(sourceOwnerId: String, targetOwnerId: String, nowEpochMs: Long): Int

    @Query("UPDATE mock_exam_attempts SET owner_id = :targetOwnerId, updated_at_epoch_ms = :nowEpochMs WHERE owner_id = :sourceOwnerId")
    suspend fun reassignMockAttempts(sourceOwnerId: String, targetOwnerId: String, nowEpochMs: Long): Int

    @Query("UPDATE ai_saved_learning_artifacts SET owner_id = :targetOwnerId, updated_at_epoch_ms = :nowEpochMs WHERE owner_id = :sourceOwnerId")
    suspend fun reassignAiArtifacts(sourceOwnerId: String, targetOwnerId: String, nowEpochMs: Long): Int

    @Query("UPDATE ai_output_reports SET owner_id = :targetOwnerId, updated_at_epoch_ms = :nowEpochMs WHERE owner_id = :sourceOwnerId")
    suspend fun reassignAiOutputReports(sourceOwnerId: String, targetOwnerId: String, nowEpochMs: Long): Int

    @Query("DELETE FROM bookmarks WHERE owner_id = :ownerId")
    suspend fun deleteBookmarksForOwner(ownerId: String)

    @Query("DELETE FROM question_reports WHERE owner_id = :ownerId")
    suspend fun deleteReportsForOwner(ownerId: String)

    @Query("DELETE FROM daily_challenge_questions WHERE owner_id = :ownerId")
    suspend fun deleteDailyChallengeQuestionsForOwner(ownerId: String)

    @Query("DELETE FROM daily_challenges WHERE owner_id = :ownerId")
    suspend fun deleteDailyChallengesForOwner(ownerId: String)

    @Query("DELETE FROM user_progress WHERE owner_id = :ownerId")
    suspend fun deleteUserProgressForOwner(ownerId: String)

    @Query("DELETE FROM question_attempt_events WHERE owner_id = :ownerId")
    suspend fun deleteAttemptEventsForOwner(ownerId: String)

    @Query("DELETE FROM mock_exam_attempts WHERE owner_id = :ownerId")
    suspend fun deleteMockAttemptsForOwner(ownerId: String)

    @Query("DELETE FROM practice_sessions WHERE owner_id = :ownerId")
    suspend fun deletePracticeSessionsForOwner(ownerId: String)

    @Query("DELETE FROM ai_saved_learning_artifacts WHERE owner_id = :ownerId")
    suspend fun deleteAiArtifactsForOwner(ownerId: String)

    @Query("DELETE FROM ai_output_reports WHERE owner_id = :ownerId")
    suspend fun deleteAiOutputReportsForOwner(ownerId: String)

    @Query("DELETE FROM user_entitlements_cache WHERE owner_id = :ownerId")
    suspend fun deleteEntitlementsForOwner(ownerId: String)

    @Transaction
    suspend fun purgeAllLocalDataForOwner(ownerId: String) {
        deleteBookmarksForOwner(ownerId)
        deleteReportsForOwner(ownerId)
        deleteDailyChallengeQuestionsForOwner(ownerId)
        deleteDailyChallengesForOwner(ownerId)
        deleteUserProgressForOwner(ownerId)
        deleteAttemptEventsForOwner(ownerId)
        deleteMockAttemptsForOwner(ownerId)
        deletePracticeSessionsForOwner(ownerId)
        deleteAiArtifactsForOwner(ownerId)
        deleteAiOutputReportsForOwner(ownerId)
        deleteEntitlementsForOwner(ownerId)
    }
}
