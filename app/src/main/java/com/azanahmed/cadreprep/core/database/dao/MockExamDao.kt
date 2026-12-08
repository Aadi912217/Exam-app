package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.MockAttemptAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptSectionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptWithRelations
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintSourceEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintWithRelations
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface MockExamDao {

    @Transaction
    @Query(
        """
        SELECT * FROM mock_blueprints
        WHERE publication_status = 'PUBLISHED'
        ORDER BY blueprint_type ASC, updated_at_epoch_ms DESC
        """,
    )
    fun observePublishedBlueprints(): Flow<List<MockBlueprintWithRelations>>

    @Transaction
    @Query(
        """
        SELECT * FROM mock_blueprints
        WHERE publication_status = 'PUBLISHED'
        ORDER BY blueprint_type ASC, updated_at_epoch_ms DESC
        """,
    )
    suspend fun getPublishedBlueprints(): List<MockBlueprintWithRelations>

    @Transaction
    @Query("SELECT * FROM mock_blueprints WHERE blueprint_id = :blueprintId")
    suspend fun getBlueprintWithRelations(blueprintId: String): MockBlueprintWithRelations?

    @Upsert
    suspend fun upsertBlueprint(blueprint: MockBlueprintEntity)

    @Query("DELETE FROM mock_blueprint_sources WHERE blueprint_id = :blueprintId")
    suspend fun deleteSourcesForBlueprint(blueprintId: String)

    @Upsert
    suspend fun upsertBlueprintSources(sources: List<MockBlueprintSourceEntity>)

    @Query("DELETE FROM mock_sections WHERE blueprint_id = :blueprintId")
    suspend fun deleteSectionsForBlueprint(blueprintId: String)

    @Upsert
    suspend fun upsertBlueprintSections(sections: List<MockSectionEntity>)

    @Transaction
    suspend fun saveFullBlueprint(
        blueprint: MockBlueprintEntity,
        sources: List<MockBlueprintSourceEntity>,
        sections: List<MockSectionEntity>,
    ) {
        upsertBlueprint(blueprint)
        deleteSourcesForBlueprint(blueprint.blueprintId)
        if (sources.isNotEmpty()) {
            upsertBlueprintSources(sources)
        }
        deleteSectionsForBlueprint(blueprint.blueprintId)
        if (sections.isNotEmpty()) {
            upsertBlueprintSections(sections)
        }
    }

    @Query(
        """
        SELECT * FROM mock_exam_attempts
        WHERE owner_id = :ownerId AND status IN ('IN_PROGRESS', 'READY')
        ORDER BY COALESCE(last_updated_epoch_ms, created_at_epoch_ms) DESC
        LIMIT 1
        """,
    )
    fun observeLatestActiveAttempt(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<MockExamAttemptEntity?>

    @Query(
        """
        SELECT * FROM mock_exam_attempts
        WHERE owner_id = :ownerId AND status IN ('IN_PROGRESS', 'READY')
        ORDER BY COALESCE(last_updated_epoch_ms, created_at_epoch_ms) DESC
        """,
    )
    suspend fun getActiveAttempts(ownerId: String = OwnerScope.GUEST_OWNER_ID): List<MockExamAttemptEntity>

    @Query(
        """
        SELECT * FROM mock_exam_attempts
        WHERE owner_id = :ownerId AND status IN ('SUBMITTED', 'AUTO_SUBMITTED')
        ORDER BY COALESCE(submitted_at_epoch_ms, created_at_epoch_ms) DESC
        LIMIT 1
        """,
    )
    fun observeLatestSubmittedAttempt(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<MockExamAttemptEntity?>

    @Query(
        """
        SELECT * FROM mock_exam_attempts
        WHERE owner_id = :ownerId
        ORDER BY created_at_epoch_ms DESC
        """,
    )
    fun observeAllAttempts(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<List<MockExamAttemptEntity>>

    @Query("SELECT * FROM mock_exam_attempts WHERE owner_id = :ownerId ORDER BY created_at_epoch_ms ASC")
    suspend fun getAllAttemptsForOwner(ownerId: String): List<MockExamAttemptEntity>

    @Query("UPDATE mock_blueprints SET publication_status = 'ARCHIVED' WHERE blueprint_id IN (:blueprintIds)")
    suspend fun archiveBlueprintsByIds(blueprintIds: List<String>)

    @Transaction
    @Query("SELECT * FROM mock_exam_attempts WHERE attempt_id = :attemptId")
    fun observeAttemptWithRelations(attemptId: String): Flow<MockAttemptWithRelations?>

    @Transaction
    @Query("SELECT * FROM mock_exam_attempts WHERE attempt_id = :attemptId")
    suspend fun getAttemptWithRelations(attemptId: String): MockAttemptWithRelations?

    @Query("SELECT * FROM mock_exam_attempts WHERE attempt_id = :attemptId")
    suspend fun getAttemptEntity(attemptId: String): MockExamAttemptEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttempt(attempt: MockExamAttemptEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttemptSections(sections: List<MockAttemptSectionEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAttemptQuestions(questions: List<MockAttemptQuestionEntity>)

    @Transaction
    suspend fun createAttemptSnapshot(
        attempt: MockExamAttemptEntity,
        sections: List<MockAttemptSectionEntity>,
        questions: List<MockAttemptQuestionEntity>,
    ) {
        insertAttempt(attempt)
        if (sections.isNotEmpty()) {
            insertAttemptSections(sections)
        }
        if (questions.isNotEmpty()) {
            insertAttemptQuestions(questions)
        }
    }

    @Query("SELECT * FROM mock_attempt_answers WHERE attempt_id = :attemptId AND question_id = :questionId")
    suspend fun getAttemptAnswer(attemptId: String, questionId: String): MockAttemptAnswerEntity?

    @Upsert
    suspend fun upsertAttemptAnswer(answer: MockAttemptAnswerEntity)

    @Query("DELETE FROM mock_attempt_answers WHERE attempt_id = :attemptId AND question_id = :questionId")
    suspend fun deleteAttemptAnswer(attemptId: String, questionId: String)

    @Query(
        """
        UPDATE mock_exam_attempts
        SET current_question_index = :currentQuestionIndex,
            last_known_remaining_ms = :remainingMs,
            last_updated_elapsed_realtime_ms = :elapsedRealtimeMs,
            last_updated_epoch_ms = :epochMs,
            updated_at_epoch_ms = :epochMs,
            time_used_seconds = :timeUsedSeconds,
            clock_anomaly_detected = :clockAnomalyDetected,
            clock_anomaly_reason = :clockAnomalyReason
        WHERE attempt_id = :attemptId AND status IN ('READY', 'IN_PROGRESS')
        """,
    )
    suspend fun updateAttemptProgressAndTimer(
        attemptId: String,
        currentQuestionIndex: Int,
        remainingMs: Long,
        elapsedRealtimeMs: Long,
        epochMs: Long,
        timeUsedSeconds: Int,
        clockAnomalyDetected: Boolean,
        clockAnomalyReason: String?,
    )

    @Query(
        """
        UPDATE mock_exam_attempts
        SET status = :finalStatus,
            submitted_at_epoch_ms = :submittedAtEpochMs,
            last_known_remaining_ms = :remainingMs,
            last_updated_elapsed_realtime_ms = :elapsedRealtimeMs,
            last_updated_epoch_ms = :submittedAtEpochMs,
            updated_at_epoch_ms = :submittedAtEpochMs,
            time_used_seconds = :timeUsedSeconds,
            clock_anomaly_detected = :clockAnomalyDetected,
            clock_anomaly_reason = :clockAnomalyReason,
            raw_score = :rawScore,
            max_score = :maxScore,
            percentage_score = :percentageScore,
            correct_count = :correctCount,
            incorrect_count = :incorrectCount,
            unanswered_count = :unansweredCount
        WHERE attempt_id = :attemptId AND status IN ('READY', 'IN_PROGRESS')
        """,
    )
    suspend fun finalizeAttemptRow(
        attemptId: String,
        finalStatus: MockAttemptStatus,
        submittedAtEpochMs: Long,
        remainingMs: Long,
        elapsedRealtimeMs: Long,
        timeUsedSeconds: Int,
        clockAnomalyDetected: Boolean,
        clockAnomalyReason: String?,
        rawScore: String,
        maxScore: String,
        percentageScore: String,
        correctCount: Int,
        incorrectCount: Int,
        unansweredCount: Int,
    ): Int
}
