package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionSubjectFilterEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionWithRelations
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface PracticeDao {

    @Transaction
    @Query(
        """
        SELECT * FROM practice_sessions
        WHERE owner_id = :ownerId AND status = 'IN_PROGRESS'
        ORDER BY last_active_at_epoch_ms DESC
        LIMIT 1
        """,
    )
    fun observeLatestInProgressSession(ownerId: String = OwnerScope.GUEST_OWNER_ID): Flow<PracticeSessionWithRelations?>

    @Query(
        """
        SELECT * FROM practice_sessions
        WHERE owner_id = :ownerId AND status = 'COMPLETED'
        ORDER BY completed_at_epoch_ms DESC
        LIMIT :limit
        """,
    )
    fun observeCompletedSessions(
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
        limit: Int = 100,
    ): Flow<List<PracticeSessionEntity>>

    @Transaction
    @Query("SELECT * FROM practice_sessions WHERE session_id = :sessionId")
    fun observeSessionWithRelations(sessionId: String): Flow<PracticeSessionWithRelations?>

    @Transaction
    @Query("SELECT * FROM practice_sessions WHERE session_id = :sessionId")
    suspend fun getSessionWithRelations(sessionId: String): PracticeSessionWithRelations?

    @Query("SELECT * FROM practice_sessions WHERE owner_id = :ownerId ORDER BY started_at_epoch_ms ASC")
    suspend fun getAllSessionsForOwner(ownerId: String): List<PracticeSessionEntity>

    @Query(
        """
        SELECT EXISTS(
            SELECT 1 FROM practice_session_questions psq
            INNER JOIN questions q ON q.question_id = psq.question_id
            WHERE psq.session_id = :sessionId
              AND (q.verification_status != 'VERIFIED' OR q.publication_status != 'PUBLISHED')
        )
        """,
    )
    suspend fun sessionContainsNonProductionQuestions(sessionId: String): Boolean

    @Query(
        """
        SELECT COUNT(DISTINCT pa.question_id) FROM practice_answers pa
        INNER JOIN practice_sessions ps ON ps.session_id = pa.session_id
        WHERE ps.owner_id = :ownerId AND pa.answered_at_epoch_ms >= :startOfDayEpochMs
        """,
    )
    fun observeDistinctAnsweredTodayCount(
        startOfDayEpochMs: Long,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSession(session: PracticeSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSubjectFilters(filters: List<PracticeSessionSubjectFilterEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSessionQuestions(questions: List<PracticeSessionQuestionEntity>)

    @Upsert
    suspend fun upsertAnswer(answer: PracticeAnswerEntity)

    @Query("DELETE FROM practice_answers WHERE session_id = :sessionId AND question_id = :questionId")
    suspend fun deleteAnswer(sessionId: String, questionId: String)

    @Query("SELECT * FROM practice_answers WHERE session_id = :sessionId")
    suspend fun getAnswersForSession(sessionId: String): List<PracticeAnswerEntity>

    @Query("SELECT * FROM practice_sessions WHERE session_id = :sessionId")
    suspend fun getSessionEntity(sessionId: String): PracticeSessionEntity?

    @Query(
        """
        UPDATE practice_sessions
        SET current_question_index = :currentIndex,
            correct_count = :correctCount,
            wrong_count = :wrongCount,
            unanswered_count = :unansweredCount,
            accumulated_time_ms = :accumulatedTimeMs,
            last_active_at_epoch_ms = :lastActiveAtEpochMs
        WHERE session_id = :sessionId
        """,
    )
    suspend fun updateSessionCountsAndProgress(
        sessionId: String,
        currentIndex: Int,
        correctCount: Int,
        wrongCount: Int,
        unansweredCount: Int,
        accumulatedTimeMs: Long,
        lastActiveAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE practice_sessions
        SET current_question_index = :currentIndex,
            accumulated_time_ms = :accumulatedTimeMs,
            last_active_at_epoch_ms = :lastActiveAtEpochMs
        WHERE session_id = :sessionId AND status = 'IN_PROGRESS'
        """,
    )
    suspend fun updateSessionPositionAndTime(
        sessionId: String,
        currentIndex: Int,
        accumulatedTimeMs: Long,
        lastActiveAtEpochMs: Long,
    )

    @Query(
        """
        UPDATE practice_sessions
        SET status = 'COMPLETED',
            completed_at_epoch_ms = :completedAtEpochMs,
            accumulated_time_ms = :accumulatedTimeMs,
            last_active_at_epoch_ms = :completedAtEpochMs
        WHERE session_id = :sessionId AND status != 'COMPLETED'
        """,
    )
    suspend fun markSessionCompleted(
        sessionId: String,
        completedAtEpochMs: Long,
        accumulatedTimeMs: Long,
    )

    @Transaction
    suspend fun createSessionWithQuestions(
        session: PracticeSessionEntity,
        subjectFilters: List<PracticeSessionSubjectFilterEntity>,
        sessionQuestions: List<PracticeSessionQuestionEntity>,
    ): Boolean {
        val insertedRowId = insertSession(session)
        if (insertedRowId == -1L) {
            return false
        }
        if (subjectFilters.isNotEmpty()) {
            insertSubjectFilters(subjectFilters)
        }
        if (sessionQuestions.isNotEmpty()) {
            insertSessionQuestions(sessionQuestions)
        }
        return true
    }

    @Transaction
    suspend fun saveAnswerAndUpdateSession(
        answer: PracticeAnswerEntity,
        currentIndex: Int,
        accumulatedTimeMs: Long,
    ) {
        val existing = getSessionEntity(answer.sessionId) ?: return
        if (existing.status != PracticeSessionStatus.IN_PROGRESS) return
        upsertAnswer(answer)
        val answers = getAnswersForSession(answer.sessionId)
        val correctCount = answers.count { it.isCorrect }
        val wrongCount = answers.count { !it.isCorrect }
        val unansweredCount = (existing.totalQuestions - answers.size).coerceAtLeast(0)
        val safeIndex = currentIndex.coerceIn(0, (existing.totalQuestions - 1).coerceAtLeast(0))
        updateSessionCountsAndProgress(
            sessionId = answer.sessionId,
            currentIndex = safeIndex,
            correctCount = correctCount,
            wrongCount = wrongCount,
            unansweredCount = unansweredCount,
            accumulatedTimeMs = maxOf(existing.accumulatedTimeMs, accumulatedTimeMs),
            lastActiveAtEpochMs = answer.answeredAtEpochMs,
        )
    }

    @Transaction
    suspend fun clearAnswerAndUpdateSession(
        sessionId: String,
        questionId: String,
        currentIndex: Int,
        accumulatedTimeMs: Long,
        nowEpochMs: Long,
    ) {
        val existing = getSessionEntity(sessionId) ?: return
        if (existing.status != PracticeSessionStatus.IN_PROGRESS) return
        deleteAnswer(sessionId, questionId)
        val answers = getAnswersForSession(sessionId)
        val correctCount = answers.count { it.isCorrect }
        val wrongCount = answers.count { !it.isCorrect }
        val unansweredCount = (existing.totalQuestions - answers.size).coerceAtLeast(0)
        val safeIndex = currentIndex.coerceIn(0, (existing.totalQuestions - 1).coerceAtLeast(0))
        updateSessionCountsAndProgress(
            sessionId = sessionId,
            currentIndex = safeIndex,
            correctCount = correctCount,
            wrongCount = wrongCount,
            unansweredCount = unansweredCount,
            accumulatedTimeMs = maxOf(existing.accumulatedTimeMs, accumulatedTimeMs),
            lastActiveAtEpochMs = nowEpochMs,
        )
    }

    @Transaction
    suspend fun completeSessionIdempotently(
        sessionId: String,
        completedAtEpochMs: Long,
        accumulatedTimeMs: Long,
    ) {
        val existing = getSessionEntity(sessionId) ?: return
        if (existing.status == PracticeSessionStatus.COMPLETED) return
        val answers = getAnswersForSession(sessionId)
        val correctCount = answers.count { it.isCorrect }
        val wrongCount = answers.count { !it.isCorrect }
        val unansweredCount = (existing.totalQuestions - answers.size).coerceAtLeast(0)
        val finalDuration = maxOf(existing.accumulatedTimeMs, accumulatedTimeMs)
        updateSessionCountsAndProgress(
            sessionId = sessionId,
            currentIndex = existing.currentQuestionIndex,
            correctCount = correctCount,
            wrongCount = wrongCount,
            unansweredCount = unansweredCount,
            accumulatedTimeMs = finalDuration,
            lastActiveAtEpochMs = completedAtEpochMs,
        )
        markSessionCompleted(
            sessionId = sessionId,
            completedAtEpochMs = completedAtEpochMs,
            accumulatedTimeMs = finalDuration,
        )
    }
}
