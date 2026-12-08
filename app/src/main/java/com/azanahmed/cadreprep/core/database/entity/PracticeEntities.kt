package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus

@Entity(
    tableName = "practice_sessions",
    indices = [
        Index(value = ["status", "last_active_at_epoch_ms"]),
        Index(value = ["completed_at_epoch_ms"]),
        Index(name = "idx_ps_owner_status_active", value = ["owner_id", "status", "last_active_at_epoch_ms"]),
        Index(name = "idx_ps_owner_completed", value = ["owner_id", "completed_at_epoch_ms"]),
    ],
)
data class PracticeSessionEntity(
    @PrimaryKey
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "practice_mode")
    val practiceMode: PracticeMode,
    @ColumnInfo(name = "feedback_mode")
    val feedbackMode: FeedbackMode,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "filter_topic_id")
    val filterTopicId: String?,
    @ColumnInfo(name = "filter_exam_id")
    val filterExamId: String?,
    @ColumnInfo(name = "difficulty_filter")
    val difficultyFilter: DifficultyFilter,
    @ColumnInfo(name = "attempt_filter")
    val attemptFilter: AttemptFilter,
    @ColumnInfo(name = "current_question_index")
    val currentQuestionIndex: Int,
    @ColumnInfo(name = "status")
    val status: PracticeSessionStatus,
    @ColumnInfo(name = "total_questions")
    val totalQuestions: Int,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "wrong_count")
    val wrongCount: Int,
    @ColumnInfo(name = "unanswered_count")
    val unansweredCount: Int,
    @ColumnInfo(name = "started_at_epoch_ms")
    val startedAtEpochMs: Long,
    @ColumnInfo(name = "completed_at_epoch_ms")
    val completedAtEpochMs: Long?,
    @ColumnInfo(name = "accumulated_time_ms")
    val accumulatedTimeMs: Long,
    @ColumnInfo(name = "last_active_at_epoch_ms")
    val lastActiveAtEpochMs: Long,
    @ColumnInfo(name = "challenge_date_key")
    val challengeDateKey: String? = null,
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = lastActiveAtEpochMs,
)

@Entity(
    tableName = "practice_session_subject_filters",
    primaryKeys = ["session_id", "subject_id"],
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["subject_id"])],
)
data class PracticeSessionSubjectFilterEntity(
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
)

@Entity(
    tableName = "practice_session_questions",
    primaryKeys = ["session_id", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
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
        Index(value = ["session_id", "question_id"], unique = true),
        Index(value = ["question_id"]),
    ],
)
data class PracticeSessionQuestionEntity(
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "question_id")
    val questionId: String,
)

@Entity(
    tableName = "practice_answers",
    primaryKeys = ["session_id", "question_id"],
    foreignKeys = [
        ForeignKey(
            entity = PracticeSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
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
        Index(value = ["question_id"]),
        Index(value = ["answered_at_epoch_ms"]),
    ],
)
data class PracticeAnswerEntity(
    @ColumnInfo(name = "session_id")
    val sessionId: String,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "selected_option_id")
    val selectedOptionId: String,
    @ColumnInfo(name = "is_correct")
    val isCorrect: Boolean,
    @ColumnInfo(name = "answering_duration_ms")
    val answeringDurationMs: Long,
    @ColumnInfo(name = "answered_at_epoch_ms")
    val answeredAtEpochMs: Long,
)

data class PracticeSessionWithRelations(
    @Embedded
    val session: PracticeSessionEntity,
    @Relation(
        parentColumn = "session_id",
        entityColumn = "session_id",
    )
    val subjectFilters: List<PracticeSessionSubjectFilterEntity>,
    @Relation(
        parentColumn = "session_id",
        entityColumn = "session_id",
    )
    val sessionQuestions: List<PracticeSessionQuestionEntity>,
    @Relation(
        parentColumn = "session_id",
        entityColumn = "session_id",
    )
    val answers: List<PracticeAnswerEntity>,
)
