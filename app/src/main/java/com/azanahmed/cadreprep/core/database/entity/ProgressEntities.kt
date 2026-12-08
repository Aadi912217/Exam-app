package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus

@Entity(
    tableName = "question_attempt_events",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["topic_id"],
            childColumns = ["topic_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(
            name = "idx_qae_unique_source_question",
            value = ["owner_id", "source_type", "source_id", "question_id"],
            unique = true,
        ),
        Index(name = "idx_qae_question_time", value = ["question_id", "answered_at_epoch_ms"]),
        Index(name = "idx_qae_subject_time", value = ["subject_id", "answered_at_epoch_ms"]),
        Index(name = "idx_qae_topic_time", value = ["topic_id", "answered_at_epoch_ms"]),
        Index(name = "idx_qae_date_key", value = ["karachi_date_key"]),
        Index(name = "idx_qae_source_time", value = ["source_type", "answered_at_epoch_ms"]),
        Index(name = "idx_qae_dev_time", value = ["is_development_content", "answered_at_epoch_ms"]),
        Index(name = "idx_qae_owner_date_key", value = ["owner_id", "karachi_date_key"]),
        Index(name = "idx_qae_owner_time", value = ["owner_id", "answered_at_epoch_ms"]),
    ],
)
data class QuestionAttemptEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,
    @ColumnInfo(name = "source_type")
    val sourceType: AttemptSourceType,
    @ColumnInfo(name = "source_id")
    val sourceId: String,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "difficulty")
    val difficulty: Difficulty,
    @ColumnInfo(name = "selected_option_id")
    val selectedOptionId: String,
    @ColumnInfo(name = "is_correct")
    val isCorrect: Boolean,
    @ColumnInfo(name = "answering_duration_ms")
    val answeringDurationMs: Long,
    @ColumnInfo(name = "answered_at_epoch_ms")
    val answeredAtEpochMs: Long,
    @ColumnInfo(name = "karachi_date_key")
    val karachiDateKey: String,
    @ColumnInfo(name = "is_mistake_revision")
    val isMistakeRevision: Boolean,
    @ColumnInfo(name = "is_development_content")
    val isDevelopmentContent: Boolean,
    @ColumnInfo(name = "verification_status_snapshot")
    val verificationStatusSnapshot: VerificationStatus,
    @ColumnInfo(name = "publication_status_snapshot")
    val publicationStatusSnapshot: PublicationStatus,
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "content_version", defaultValue = "1")
    val contentVersion: Int = 1,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = answeredAtEpochMs,
)

@Entity(
    tableName = "user_progress",
    primaryKeys = ["owner_id", "question_id"],
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
        ForeignKey(
            entity = TopicEntity::class,
            parentColumns = ["topic_id"],
            childColumns = ["topic_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "idx_up_owner_revision_subject", value = ["owner_id", "needs_revision", "subject_id"]),
        Index(name = "idx_up_owner_topic", value = ["owner_id", "topic_id"]),
        Index(name = "idx_up_owner_last_attempted", value = ["owner_id", "last_attempted_at_epoch_ms"]),
        Index(name = "idx_up_owner_subject_revision", value = ["owner_id", "subject_id", "needs_revision"]),
        Index(name = "idx_up_question_id", value = ["question_id"]),
        Index(name = "idx_up_subject_id", value = ["subject_id"]),
        Index(name = "idx_up_topic_id", value = ["topic_id"]),
    ],
)
data class UserProgressEntity(
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "total_attempts")
    val totalAttempts: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "incorrect_count")
    val incorrectCount: Int,
    @ColumnInfo(name = "last_attempted_at_epoch_ms")
    val lastAttemptedAtEpochMs: Long,
    @ColumnInfo(name = "total_duration_ms")
    val totalDurationMs: Long,
    @ColumnInfo(name = "avg_duration_ms")
    val avgDurationMs: Long,
    @ColumnInfo(name = "needs_revision")
    val needsRevision: Boolean,
    @ColumnInfo(name = "consecutive_correct_revision")
    val consecutiveCorrectRevision: Int,
    @ColumnInfo(name = "last_correct")
    val lastCorrect: Boolean,
    @ColumnInfo(name = "last_incorrect_at_epoch_ms")
    val lastIncorrectAtEpochMs: Long?,
    @ColumnInfo(name = "mastered_at_epoch_ms")
    val masteredAtEpochMs: Long?,
    @ColumnInfo(name = "is_development_content")
    val isDevelopmentContent: Boolean,
)

@Entity(
    tableName = "daily_challenges",
    primaryKeys = ["owner_id", "date_key"],
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["practice_session_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(name = "idx_dc_owner_status_date", value = ["owner_id", "status", "date_key"]),
        Index(name = "idx_dc_session_id", value = ["practice_session_id"]),
    ],
)
data class DailyChallengeEntity(
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "date_key")
    val dateKey: String,
    @ColumnInfo(name = "challenge_id")
    val challengeId: String,
    @ColumnInfo(name = "is_development_content")
    val isDevelopmentContent: Boolean,
    @ColumnInfo(name = "question_count")
    val questionCount: Int,
    @ColumnInfo(name = "practice_session_id")
    val practiceSessionId: String?,
    @ColumnInfo(name = "status")
    val status: DailyChallengeStatus,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
    @ColumnInfo(name = "unanswered_count")
    val unansweredCount: Int,
    @ColumnInfo(name = "duration_ms")
    val durationMs: Long,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "started_at_epoch_ms")
    val startedAtEpochMs: Long?,
    @ColumnInfo(name = "completed_at_epoch_ms")
    val completedAtEpochMs: Long?,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = completedAtEpochMs ?: startedAtEpochMs ?: createdAtEpochMs,
)

@Entity(
    tableName = "daily_challenge_questions",
    primaryKeys = ["owner_id", "date_key", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = DailyChallengeEntity::class,
            parentColumns = ["owner_id", "date_key"],
            childColumns = ["owner_id", "date_key"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "idx_dcq_unique_question", value = ["owner_id", "date_key", "question_id"], unique = true),
        Index(name = "idx_dcq_question_id", value = ["question_id"]),
    ],
)
data class DailyChallengeQuestionEntity(
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "date_key")
    val dateKey: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "question_id")
    val questionId: String,
)

data class DailyChallengeWithQuestions(
    val challenge: DailyChallengeEntity,
    val questions: List<DailyChallengeQuestionEntity>,
)
