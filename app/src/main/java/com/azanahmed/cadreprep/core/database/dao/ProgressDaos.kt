package com.azanahmed.cadreprep.core.database.dao

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeWithQuestions
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.UserProgressEntity
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

data class ProgressSummaryTuple(
    @ColumnInfo(name = "total_events")
    val totalEvents: Int,
    @ColumnInfo(name = "distinct_questions")
    val distinctQuestions: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
    @ColumnInfo(name = "avg_answering_duration_ms")
    val avgAnsweringDurationMs: Double,
)

data class SubjectAggregationTuple(
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
    @ColumnInfo(name = "total_events")
    val totalEvents: Int,
    @ColumnInfo(name = "distinct_questions")
    val distinctQuestions: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
    @ColumnInfo(name = "avg_answering_duration_ms")
    val avgAnsweringDurationMs: Double,
    @ColumnInfo(name = "last_attempted_at_epoch_ms")
    val lastAttemptedAtEpochMs: Long?,
)

data class TopicAggregationTuple(
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "topic_name")
    val topicName: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
    @ColumnInfo(name = "total_events")
    val totalEvents: Int,
    @ColumnInfo(name = "distinct_questions")
    val distinctQuestions: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
    @ColumnInfo(name = "avg_answering_duration_ms")
    val avgAnsweringDurationMs: Double,
    @ColumnInfo(name = "last_attempted_at_epoch_ms")
    val lastAttemptedAtEpochMs: Long?,
)

data class DailyTrendTuple(
    @ColumnInfo(name = "karachi_date_key")
    val karachiDateKey: String,
    @ColumnInfo(name = "total_events")
    val totalEvents: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
)

data class SourceComparisonTuple(
    @ColumnInfo(name = "source_type")
    val sourceType: AttemptSourceType,
    @ColumnInfo(name = "total_events")
    val totalEvents: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "avg_answering_duration_ms")
    val avgAnsweringDurationMs: Double,
)

data class MistakeJoinedTuple(
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "statement")
    val statement: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "topic_name")
    val topicName: String,
    @ColumnInfo(name = "difficulty")
    val difficulty: Difficulty,
    @ColumnInfo(name = "total_attempts")
    val totalAttempts: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "incorrect_count")
    val incorrectCount: Int,
    @ColumnInfo(name = "needs_revision")
    val needsRevision: Boolean,
    @ColumnInfo(name = "consecutive_correct_revision")
    val consecutiveCorrectRevision: Int,
    @ColumnInfo(name = "last_attempted_at_epoch_ms")
    val lastAttemptedAtEpochMs: Long,
    @ColumnInfo(name = "last_incorrect_at_epoch_ms")
    val lastIncorrectAtEpochMs: Long?,
    @ColumnInfo(name = "mastered_at_epoch_ms")
    val masteredAtEpochMs: Long?,
    @ColumnInfo(name = "is_bookmarked")
    val isBookmarked: Boolean,
)

data class MistakeSummaryTuple(
    @ColumnInfo(name = "active_mistakes_count")
    val activeMistakesCount: Int,
    @ColumnInfo(name = "mastered_count")
    val masteredCount: Int,
    @ColumnInfo(name = "all_missed_count")
    val allMissedCount: Int,
    @ColumnInfo(name = "bookmark_count")
    val bookmarkCount: Int,
)

data class SubjectPracticeCountTuple(
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "subject_name")
    val subjectName: String,
    @ColumnInfo(name = "eligible_question_count")
    val eligibleQuestionCount: Int,
    @ColumnInfo(name = "attempted_distinct_count")
    val attemptedDistinctCount: Int,
)

@Dao
interface ProgressDao {

    @Upsert
    suspend fun upsertAttemptEvent(event: QuestionAttemptEventEntity)

    @Upsert
    suspend fun upsertAttemptEvents(events: List<QuestionAttemptEventEntity>)

    @Query("DELETE FROM question_attempt_events WHERE event_id = :eventId")
    suspend fun deleteAttemptEventById(eventId: String)

    @Query(
        """
        SELECT * FROM question_attempt_events
        WHERE owner_id = :ownerId AND question_id = :questionId
        ORDER BY answered_at_epoch_ms ASC, event_id ASC
        """,
    )
    suspend fun getEventsForQuestion(
        questionId: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<QuestionAttemptEventEntity>

    @Query(
        """
        SELECT * FROM question_attempt_events
        WHERE owner_id = :ownerId
        ORDER BY question_id ASC, answered_at_epoch_ms ASC, event_id ASC
        """,
    )
    suspend fun getAllEventsOrdered(
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<QuestionAttemptEventEntity>

    @Query(
        """
        SELECT * FROM question_attempt_events
        WHERE owner_id = :ownerId
        ORDER BY answered_at_epoch_ms ASC, event_id ASC
        """,
    )
    suspend fun getAttemptEventsForOwner(ownerId: String): List<QuestionAttemptEventEntity>

    @Query("SELECT * FROM user_progress WHERE owner_id = :ownerId AND question_id = :questionId")
    suspend fun getUserProgress(
        questionId: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): UserProgressEntity?

    @Query("SELECT * FROM user_progress WHERE owner_id = :ownerId")
    suspend fun getUserProgressForOwner(ownerId: String): List<UserProgressEntity>

    @Upsert
    suspend fun upsertUserProgress(progress: UserProgressEntity)

    @Upsert
    suspend fun upsertAllUserProgress(items: List<UserProgressEntity>)

    @Query("DELETE FROM user_progress WHERE owner_id = :ownerId AND question_id = :questionId")
    suspend fun deleteUserProgress(
        questionId: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    )

    @Query("DELETE FROM user_progress WHERE owner_id = :ownerId")
    suspend fun clearAllUserProgress(ownerId: String = OwnerScope.GUEST_OWNER_ID)

    @Query(
        """
        SELECT COUNT(DISTINCT question_id) FROM question_attempt_events
        WHERE owner_id = :ownerId
          AND karachi_date_key = :karachiDateKey
          AND (:onlyVerifiedPublished = 0 OR is_development_content = 0)
        """,
    )
    fun observeDistinctAnsweredForDateKey(
        karachiDateKey: String,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<Int>
}

@Dao
interface RevisionDao {

    @Query(
        """
        SELECT
            COALESCE(SUM(CASE WHEN up.needs_revision = 1 THEN 1 ELSE 0 END), 0) AS active_mistakes_count,
            COALESCE(SUM(CASE WHEN up.needs_revision = 0 AND up.incorrect_count > 0 AND up.mastered_at_epoch_ms IS NOT NULL THEN 1 ELSE 0 END), 0) AS mastered_count,
            COALESCE(SUM(CASE WHEN up.incorrect_count > 0 THEN 1 ELSE 0 END), 0) AS all_missed_count,
            (
                SELECT COUNT(*) FROM bookmarks b
                INNER JOIN questions bq ON bq.question_id = b.question_id
                WHERE b.owner_id = :ownerId
                  AND b.is_deleted = 0
                  AND (:onlyVerifiedPublished = 0 OR (bq.verification_status = 'VERIFIED' AND bq.publication_status = 'PUBLISHED'))
                  AND bq.verification_status != 'RETIRED'
                  AND bq.publication_status != 'ARCHIVED'
            ) AS bookmark_count
        FROM user_progress up
        INNER JOIN questions q ON q.question_id = up.question_id
        WHERE up.owner_id = :ownerId
          AND up.incorrect_count > 0
          AND (:onlyVerifiedPublished = 0 OR up.is_development_content = 0)
          AND (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
        """,
    )
    fun observeMistakeSummary(
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<MistakeSummaryTuple>

    @Query(
        """
        SELECT
            up.question_id AS question_id,
            q.statement AS statement,
            up.subject_id AS subject_id,
            s.name AS subject_name,
            up.topic_id AS topic_id,
            t.name AS topic_name,
            q.difficulty AS difficulty,
            up.total_attempts AS total_attempts,
            up.correct_count AS correct_count,
            up.incorrect_count AS incorrect_count,
            up.needs_revision AS needs_revision,
            up.consecutive_correct_revision AS consecutive_correct_revision,
            up.last_attempted_at_epoch_ms AS last_attempted_at_epoch_ms,
            up.last_incorrect_at_epoch_ms AS last_incorrect_at_epoch_ms,
            up.mastered_at_epoch_ms AS mastered_at_epoch_ms,
            CASE WHEN EXISTS(
                SELECT 1 FROM bookmarks b
                WHERE b.owner_id = :ownerId
                  AND b.is_deleted = 0
                  AND b.question_id = up.question_id
            ) THEN 1 ELSE 0 END AS is_bookmarked
        FROM user_progress up
        INNER JOIN questions q ON q.question_id = up.question_id
        INNER JOIN subjects s ON s.subject_id = up.subject_id
        INNER JOIN topics t ON t.topic_id = up.topic_id
        WHERE up.owner_id = :ownerId
          AND up.incorrect_count > 0
          AND (:onlyVerifiedPublished = 0 OR up.is_development_content = 0)
          AND (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
        ORDER BY COALESCE(up.last_incorrect_at_epoch_ms, up.last_attempted_at_epoch_ms) DESC
        """,
    )
    fun observeAllMissedQuestions(
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<MistakeJoinedTuple>>

    @Query(
        """
        SELECT up.question_id FROM user_progress up
        INNER JOIN questions q ON q.question_id = up.question_id
        WHERE up.owner_id = :ownerId
          AND up.needs_revision = 1
          AND (:onlyVerifiedPublished = 0 OR up.is_development_content = 0)
          AND (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
          AND (:subjectId IS NULL OR up.subject_id = :subjectId)
          AND (:topicId IS NULL OR up.topic_id = :topicId)
        ORDER BY COALESCE(up.last_incorrect_at_epoch_ms, up.last_attempted_at_epoch_ms) DESC
        """,
    )
    suspend fun getRevisionCandidateQuestionIds(
        onlyVerifiedPublished: Boolean,
        subjectId: String?,
        topicId: String?,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<String>

    @Query(
        """
        SELECT b.question_id FROM bookmarks b
        INNER JOIN questions q ON q.question_id = b.question_id
        WHERE b.owner_id = :ownerId
          AND b.is_deleted = 0
          AND (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
          AND q.verification_status != 'RETIRED'
          AND q.publication_status != 'ARCHIVED'
          AND (:subjectId IS NULL OR q.subject_id = :subjectId)
        ORDER BY b.created_at_epoch_ms DESC
        """,
    )
    suspend fun getBookmarkedQuestionIds(
        onlyVerifiedPublished: Boolean,
        subjectId: String?,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<String>
}

@Dao
interface AnalyticsDao {

    @Query(
        """
        SELECT
            COUNT(*) AS total_events,
            COUNT(DISTINCT question_id) AS distinct_questions,
            COALESCE(SUM(CASE WHEN is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct_count,
            COALESCE(SUM(CASE WHEN is_correct = 0 THEN 1 ELSE 0 END), 0) AS wrong_count,
            COALESCE(AVG(CAST(answering_duration_ms AS REAL)), 0.0) AS avg_answering_duration_ms
        FROM question_attempt_events
        WHERE owner_id = :ownerId
          AND answered_at_epoch_ms >= :windowStartEpochMs
          AND (:onlyVerifiedPublished = 0 OR is_development_content = 0)
        """,
    )
    fun observeSummaryInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<ProgressSummaryTuple>

    @Query(
        """
        SELECT
            s.subject_id AS subject_id,
            s.name AS subject_name,
            s.display_order AS display_order,
            COUNT(e.event_id) AS total_events,
            COUNT(DISTINCT e.question_id) AS distinct_questions,
            COALESCE(SUM(CASE WHEN e.is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct_count,
            COALESCE(SUM(CASE WHEN e.is_correct = 0 THEN 1 ELSE 0 END), 0) AS wrong_count,
            COALESCE(AVG(CAST(e.answering_duration_ms AS REAL)), 0.0) AS avg_answering_duration_ms,
            MAX(e.answered_at_epoch_ms) AS last_attempted_at_epoch_ms
        FROM subjects s
        LEFT JOIN question_attempt_events e
            ON e.owner_id = :ownerId
           AND e.subject_id = s.subject_id
           AND e.answered_at_epoch_ms >= :windowStartEpochMs
           AND (:onlyVerifiedPublished = 0 OR e.is_development_content = 0)
        WHERE s.active = 1
        GROUP BY s.subject_id, s.name, s.display_order
        ORDER BY s.display_order ASC
        """,
    )
    fun observeSubjectAggregationsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<SubjectAggregationTuple>>

    @Query(
        """
        SELECT
            t.topic_id AS topic_id,
            s.subject_id AS subject_id,
            s.name AS subject_name,
            t.name AS topic_name,
            t.display_order AS display_order,
            COUNT(e.event_id) AS total_events,
            COUNT(DISTINCT e.question_id) AS distinct_questions,
            COALESCE(SUM(CASE WHEN e.is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct_count,
            COALESCE(SUM(CASE WHEN e.is_correct = 0 THEN 1 ELSE 0 END), 0) AS wrong_count,
            COALESCE(AVG(CAST(e.answering_duration_ms AS REAL)), 0.0) AS avg_answering_duration_ms,
            MAX(e.answered_at_epoch_ms) AS last_attempted_at_epoch_ms
        FROM topics t
        INNER JOIN subjects s ON s.subject_id = t.subject_id
        LEFT JOIN question_attempt_events e
            ON e.owner_id = :ownerId
           AND e.topic_id = t.topic_id
           AND e.answered_at_epoch_ms >= :windowStartEpochMs
           AND (:onlyVerifiedPublished = 0 OR e.is_development_content = 0)
        WHERE t.active = 1
          AND (:subjectId IS NULL OR t.subject_id = :subjectId)
        GROUP BY t.topic_id, s.subject_id, s.name, t.name, t.display_order
        ORDER BY s.display_order ASC, t.display_order ASC
        """,
    )
    fun observeTopicAggregationsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        subjectId: String?,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<TopicAggregationTuple>>

    @Query(
        """
        SELECT
            karachi_date_key AS karachi_date_key,
            COUNT(*) AS total_events,
            COALESCE(SUM(CASE WHEN is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct_count,
            COALESCE(SUM(CASE WHEN is_correct = 0 THEN 1 ELSE 0 END), 0) AS wrong_count
        FROM question_attempt_events
        WHERE owner_id = :ownerId
          AND answered_at_epoch_ms >= :windowStartEpochMs
          AND (:onlyVerifiedPublished = 0 OR is_development_content = 0)
        GROUP BY karachi_date_key
        ORDER BY karachi_date_key ASC
        """,
    )
    fun observeDailyTrendsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<DailyTrendTuple>>

    @Query(
        """
        SELECT
            source_type AS source_type,
            COUNT(*) AS total_events,
            COALESCE(SUM(CASE WHEN is_correct = 1 THEN 1 ELSE 0 END), 0) AS correct_count,
            COALESCE(AVG(CAST(answering_duration_ms AS REAL)), 0.0) AS avg_answering_duration_ms
        FROM question_attempt_events
        WHERE owner_id = :ownerId
          AND answered_at_epoch_ms >= :windowStartEpochMs
          AND (:onlyVerifiedPublished = 0 OR is_development_content = 0)
        GROUP BY source_type
        """,
    )
    fun observeSourceComparisonsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<SourceComparisonTuple>>

    @Query(
        """
        SELECT COALESCE(SUM(ps.accumulated_time_ms), 0)
        FROM practice_sessions ps
        WHERE ps.owner_id = :ownerId
          AND COALESCE(ps.completed_at_epoch_ms, ps.last_active_at_epoch_ms) >= :windowStartEpochMs
          AND (
              :onlyVerifiedPublished = 0 OR NOT EXISTS (
                  SELECT 1 FROM practice_session_questions psq
                  INNER JOIN questions q ON q.question_id = psq.question_id
                  WHERE psq.session_id = ps.session_id
                    AND (q.verification_status != 'VERIFIED' OR q.publication_status != 'PUBLISHED')
              )
          )
        """,
    )
    fun observePracticeStudyTimeMsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<Long>

    @Query(
        """
        SELECT COALESCE(SUM(CAST(time_used_seconds AS INTEGER) * 1000), 0)
        FROM mock_exam_attempts
        WHERE owner_id = :ownerId
          AND status IN ('SUBMITTED', 'AUTO_SUBMITTED')
          AND COALESCE(submitted_at_epoch_ms, created_at_epoch_ms) >= :windowStartEpochMs
          AND (:onlyVerifiedPublished = 0 OR is_development_simulation = 0)
        """,
    )
    fun observeMockStudyTimeMsInWindow(
        windowStartEpochMs: Long,
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<Long>

    @Query(
        """
        SELECT
            s.subject_id AS subject_id,
            s.name AS subject_name,
            (
                SELECT COUNT(*) FROM questions q
                WHERE q.subject_id = s.subject_id
                  AND (:onlyVerifiedPublished = 0 OR (q.verification_status = 'VERIFIED' AND q.publication_status = 'PUBLISHED'))
                  AND q.verification_status != 'RETIRED'
                  AND q.publication_status != 'ARCHIVED'
            ) AS eligible_question_count,
            (
                SELECT COUNT(DISTINCT e.question_id) FROM question_attempt_events e
                WHERE e.owner_id = :ownerId
                  AND e.subject_id = s.subject_id
                  AND (:onlyVerifiedPublished = 0 OR e.is_development_content = 0)
            ) AS attempted_distinct_count
        FROM subjects s
        WHERE s.active = 1
        ORDER BY s.display_order ASC
        """,
    )
    fun observeSubjectPracticeCoverage(
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<SubjectPracticeCountTuple>>
}

@Dao
interface DailyChallengeDao {

    @Query("SELECT * FROM daily_challenges WHERE owner_id = :ownerId AND date_key = :dateKey")
    fun observeChallengeEntity(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<DailyChallengeEntity?>

    @Query(
        """
        SELECT * FROM daily_challenge_questions
        WHERE owner_id = :ownerId AND date_key = :dateKey
        ORDER BY order_index ASC
        """,
    )
    fun observeChallengeQuestionEntities(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<DailyChallengeQuestionEntity>>

    fun observeChallengeWithQuestions(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<DailyChallengeWithQuestions?> =
        combine(
            observeChallengeEntity(dateKey = dateKey, ownerId = ownerId),
            observeChallengeQuestionEntities(dateKey = dateKey, ownerId = ownerId),
        ) { challenge, questions ->
            challenge?.let { DailyChallengeWithQuestions(challenge = it, questions = questions) }
        }

    @Query("SELECT * FROM daily_challenges WHERE owner_id = :ownerId AND date_key = :dateKey")
    suspend fun getChallengeEntity(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): DailyChallengeEntity?

    @Query(
        """
        SELECT * FROM daily_challenge_questions
        WHERE owner_id = :ownerId AND date_key = :dateKey
        ORDER BY order_index ASC
        """,
    )
    suspend fun getChallengeQuestionEntities(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<DailyChallengeQuestionEntity>

    @Transaction
    suspend fun getChallengeWithQuestions(
        dateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): DailyChallengeWithQuestions? {
        val challenge = getChallengeEntity(dateKey = dateKey, ownerId = ownerId) ?: return null
        val questions = getChallengeQuestionEntities(dateKey = dateKey, ownerId = ownerId)
        return DailyChallengeWithQuestions(challenge = challenge, questions = questions)
    }

    @Query("SELECT * FROM daily_challenges WHERE owner_id = :ownerId ORDER BY date_key DESC")
    fun observeAllChallenges(
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<DailyChallengeEntity>>

    @Query("SELECT * FROM daily_challenges WHERE owner_id = :ownerId ORDER BY date_key DESC")
    suspend fun getAllChallenges(
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<DailyChallengeEntity>

    @Query(
        """
        SELECT date_key FROM daily_challenges
        WHERE owner_id = :ownerId
          AND status = 'COMPLETED'
          AND (:onlyVerifiedPublished = 0 OR is_development_content = 0)
        ORDER BY date_key DESC
        """,
    )
    fun observeCompletedDateKeys(
        onlyVerifiedPublished: Boolean,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): Flow<List<String>>

    @Query(
        """
        SELECT DISTINCT dcq.question_id
        FROM daily_challenge_questions dcq
        INNER JOIN daily_challenges dc
            ON dc.owner_id = dcq.owner_id
           AND dc.date_key = dcq.date_key
        WHERE dc.owner_id = :ownerId
          AND dc.date_key >= :sinceDateKey
          AND dc.date_key != :excludeDateKey
        """,
    )
    suspend fun getRecentChallengedQuestionIds(
        sinceDateKey: String,
        excludeDateKey: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChallenge(challenge: DailyChallengeEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertChallengeQuestions(questions: List<DailyChallengeQuestionEntity>)

    @Upsert
    suspend fun upsertChallenge(challenge: DailyChallengeEntity)

    @Upsert
    suspend fun upsertChallengeQuestions(questions: List<DailyChallengeQuestionEntity>)

    @Transaction
    suspend fun insertChallengeWithQuestions(
        challenge: DailyChallengeEntity,
        questions: List<DailyChallengeQuestionEntity>,
    ): Boolean {
        val rowId = insertChallenge(challenge)
        if (rowId == -1L) return false
        if (questions.isNotEmpty()) {
            insertChallengeQuestions(questions)
        }
        return true
    }

    @Transaction
    suspend fun upsertChallengeWithQuestions(
        challenge: DailyChallengeEntity,
        questions: List<DailyChallengeQuestionEntity>,
    ) {
        upsertChallenge(challenge)
        if (questions.isNotEmpty()) {
            upsertChallengeQuestions(questions)
        }
    }

    @Query(
        """
        UPDATE daily_challenges
        SET practice_session_id = :practiceSessionId,
            status = :status,
            started_at_epoch_ms = COALESCE(started_at_epoch_ms, :startedAtEpochMs),
            updated_at_epoch_ms = :startedAtEpochMs
        WHERE owner_id = :ownerId AND date_key = :dateKey
        """,
    )
    suspend fun attachPracticeSession(
        dateKey: String,
        practiceSessionId: String,
        status: DailyChallengeStatus,
        startedAtEpochMs: Long,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    )

    @Query(
        """
        UPDATE daily_challenges
        SET status = :status,
            correct_count = :correctCount,
            wrong_count = :wrongCount,
            unanswered_count = :unansweredCount,
            duration_ms = :durationMs,
            completed_at_epoch_ms = :completedAtEpochMs,
            updated_at_epoch_ms = :updatedAtEpochMs
        WHERE owner_id = :ownerId AND date_key = :dateKey
        """,
    )
    suspend fun updateChallengeStats(
        dateKey: String,
        status: DailyChallengeStatus,
        correctCount: Int,
        wrongCount: Int,
        unansweredCount: Int,
        durationMs: Long,
        completedAtEpochMs: Long?,
        updatedAtEpochMs: Long = completedAtEpochMs ?: System.currentTimeMillis(),
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    )
}
