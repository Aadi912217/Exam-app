package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus

@Entity(
    tableName = "mock_blueprints",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["exam_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ExaminationAuthorityEntity::class,
            parentColumns = ["id"],
            childColumns = ["authority_id"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index(name = "idx_mock_blueprints_exam_id", value = ["exam_id"]),
        Index(name = "idx_mock_blueprints_authority_id", value = ["authority_id"]),
        Index(name = "idx_mock_blueprints_pub_type", value = ["publication_status", "blueprint_type"]),
    ],
)
data class MockBlueprintEntity(
    @PrimaryKey
    @ColumnInfo(name = "blueprint_id")
    val blueprintId: String,
    @ColumnInfo(name = "exam_id")
    val examId: String?,
    @ColumnInfo(name = "authority_id")
    val authorityId: String?,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "blueprint_type")
    val blueprintType: MockBlueprintType,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: MockBlueprintVerificationStatus,
    @ColumnInfo(name = "publication_status")
    val publicationStatus: MockBlueprintPublicationStatus,
    @ColumnInfo(name = "duration_seconds")
    val durationSeconds: Int,
    @ColumnInfo(name = "total_questions")
    val totalQuestions: Int,
    @ColumnInfo(name = "default_positive_marks")
    val defaultPositiveMarks: String,
    @ColumnInfo(name = "default_negative_marks")
    val defaultNegativeMarks: String,
    @ColumnInfo(name = "unattempted_marks")
    val unattemptedMarks: String,
    @ColumnInfo(name = "passing_percentage")
    val passingPercentage: String?,
    @ColumnInfo(name = "allow_pause_exit")
    val allowPauseExit: Boolean,
    @ColumnInfo(name = "allow_section_jumping")
    val allowSectionJumping: Boolean,
    @ColumnInfo(name = "section_locked")
    val sectionLocked: Boolean,
    @ColumnInfo(name = "shuffle_questions")
    val shuffleQuestions: Boolean,
    @ColumnInfo(name = "instructions_text")
    val instructionsText: String,
    @ColumnInfo(name = "content_version")
    val contentVersion: Int,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "mock_blueprint_sources",
    foreignKeys = [
        ForeignKey(
            entity = MockBlueprintEntity::class,
            parentColumns = ["blueprint_id"],
            childColumns = ["blueprint_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(name = "idx_mock_blueprint_sources_blueprint_id", value = ["blueprint_id"]),
    ],
)
data class MockBlueprintSourceEntity(
    @PrimaryKey
    @ColumnInfo(name = "source_id")
    val sourceId: String,
    @ColumnInfo(name = "blueprint_id")
    val blueprintId: String,
    @ColumnInfo(name = "source_title")
    val sourceTitle: String,
    @ColumnInfo(name = "issuing_authority")
    val issuingAuthority: String,
    @ColumnInfo(name = "official_url")
    val officialUrl: String,
    @ColumnInfo(name = "document_section")
    val documentSection: String?,
    @ColumnInfo(name = "verification_date_epoch_ms")
    val verificationDateEpochMs: Long,
    @ColumnInfo(name = "applicable_exam_note")
    val applicableExamNote: String,
)

@Entity(
    tableName = "mock_sections",
    foreignKeys = [
        ForeignKey(
            entity = MockBlueprintEntity::class,
            parentColumns = ["blueprint_id"],
            childColumns = ["blueprint_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(
            name = "idx_mock_sections_blueprint_order",
            value = ["blueprint_id", "order_index"],
            unique = true,
        ),
    ],
)
data class MockSectionEntity(
    @PrimaryKey
    @ColumnInfo(name = "section_id")
    val sectionId: String,
    @ColumnInfo(name = "blueprint_id")
    val blueprintId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "question_count")
    val questionCount: Int,
    @ColumnInfo(name = "positive_marks")
    val positiveMarks: String,
    @ColumnInfo(name = "negative_marks")
    val negativeMarks: String,
    @ColumnInfo(name = "unattempted_marks")
    val unattemptedMarks: String,
    @ColumnInfo(name = "section_duration_seconds")
    val sectionDurationSeconds: Int?,
    @ColumnInfo(name = "filter_subject_ids_csv")
    val filterSubjectIdsCsv: String,
    @ColumnInfo(name = "filter_topic_id")
    val filterTopicId: String?,
    @ColumnInfo(name = "filter_difficulty")
    val filterDifficulty: String?,
    @ColumnInfo(name = "filter_exam_id")
    val filterExamId: String?,
)

data class MockBlueprintWithRelations(
    @Embedded
    val blueprint: MockBlueprintEntity,
    @Relation(
        parentColumn = "blueprint_id",
        entityColumn = "blueprint_id",
    )
    val sources: List<MockBlueprintSourceEntity>,
    @Relation(
        parentColumn = "blueprint_id",
        entityColumn = "blueprint_id",
    )
    val sections: List<MockSectionEntity>,
)

@Entity(
    tableName = "mock_exam_attempts",
    indices = [
        Index(name = "idx_mock_attempts_status_updated", value = ["status", "last_updated_epoch_ms"]),
        Index(name = "idx_mock_attempts_submitted_at", value = ["submitted_at_epoch_ms"]),
        Index(name = "idx_mock_attempts_owner_status_updated", value = ["owner_id", "status", "last_updated_epoch_ms"]),
        Index(name = "idx_mock_attempts_owner_submitted", value = ["owner_id", "submitted_at_epoch_ms"]),
    ],
)
data class MockExamAttemptEntity(
    @PrimaryKey
    @ColumnInfo(name = "attempt_id")
    val attemptId: String,
    @ColumnInfo(name = "blueprint_id")
    val blueprintId: String?,
    @ColumnInfo(name = "blueprint_type")
    val blueprintType: MockBlueprintType,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: MockBlueprintVerificationStatus,
    @ColumnInfo(name = "exam_id")
    val examId: String?,
    @ColumnInfo(name = "authority_id")
    val authorityId: String?,
    @ColumnInfo(name = "title_snapshot")
    val titleSnapshot: String,
    @ColumnInfo(name = "duration_seconds_snapshot")
    val durationSecondsSnapshot: Int,
    @ColumnInfo(name = "total_questions_snapshot")
    val totalQuestionsSnapshot: Int,
    @ColumnInfo(name = "positive_marks_snapshot")
    val positiveMarksSnapshot: String,
    @ColumnInfo(name = "negative_marks_snapshot")
    val negativeMarksSnapshot: String,
    @ColumnInfo(name = "unattempted_marks_snapshot")
    val unattemptedMarksSnapshot: String,
    @ColumnInfo(name = "passing_percentage_snapshot")
    val passingPercentageSnapshot: String?,
    @ColumnInfo(name = "allow_pause_exit_snapshot")
    val allowPauseExitSnapshot: Boolean,
    @ColumnInfo(name = "section_locked_snapshot")
    val sectionLockedSnapshot: Boolean,
    @ColumnInfo(name = "authoritative_source_summary_snapshot")
    val authoritativeSourceSummarySnapshot: String?,
    @ColumnInfo(name = "status")
    val status: MockAttemptStatus,
    @ColumnInfo(name = "current_question_index")
    val currentQuestionIndex: Int,
    @ColumnInfo(name = "started_at_epoch_ms")
    val startedAtEpochMs: Long?,
    @ColumnInfo(name = "started_elapsed_realtime_ms")
    val startedElapsedRealtimeMs: Long?,
    @ColumnInfo(name = "started_boot_count")
    val startedBootCount: Int?,
    @ColumnInfo(name = "deadline_epoch_ms")
    val deadlineEpochMs: Long?,
    @ColumnInfo(name = "last_known_remaining_ms")
    val lastKnownRemainingMs: Long,
    @ColumnInfo(name = "last_updated_elapsed_realtime_ms")
    val lastUpdatedElapsedRealtimeMs: Long?,
    @ColumnInfo(name = "last_updated_epoch_ms")
    val lastUpdatedEpochMs: Long?,
    @ColumnInfo(name = "submitted_at_epoch_ms")
    val submittedAtEpochMs: Long?,
    @ColumnInfo(name = "time_used_seconds")
    val timeUsedSeconds: Int,
    @ColumnInfo(name = "clock_anomaly_detected")
    val clockAnomalyDetected: Boolean,
    @ColumnInfo(name = "clock_anomaly_reason")
    val clockAnomalyReason: String?,
    @ColumnInfo(name = "is_development_simulation")
    val isDevelopmentSimulation: Boolean,
    @ColumnInfo(name = "raw_score")
    val rawScore: String?,
    @ColumnInfo(name = "max_score")
    val maxScore: String?,
    @ColumnInfo(name = "percentage_score")
    val percentageScore: String?,
    @ColumnInfo(name = "correct_count")
    val correctCount: Int,
    @ColumnInfo(name = "incorrect_count")
    val incorrectCount: Int,
    @ColumnInfo(name = "unanswered_count")
    val unansweredCount: Int,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = lastUpdatedEpochMs ?: createdAtEpochMs,
)

@Entity(
    tableName = "mock_attempt_sections",
    primaryKeys = ["attempt_id", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = MockExamAttemptEntity::class,
            parentColumns = ["attempt_id"],
            childColumns = ["attempt_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class MockAttemptSectionEntity(
    @ColumnInfo(name = "attempt_id")
    val attemptId: String,
    @ColumnInfo(name = "section_id")
    val sectionId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "question_count")
    val questionCount: Int,
    @ColumnInfo(name = "positive_marks")
    val positiveMarks: String,
    @ColumnInfo(name = "negative_marks")
    val negativeMarks: String,
    @ColumnInfo(name = "unattempted_marks")
    val unattemptedMarks: String,
)

@Entity(
    tableName = "mock_attempt_questions",
    primaryKeys = ["attempt_id", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = MockExamAttemptEntity::class,
            parentColumns = ["attempt_id"],
            childColumns = ["attempt_id"],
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
        Index(
            name = "idx_mock_attempt_questions_unique",
            value = ["attempt_id", "question_id"],
            unique = true,
        ),
        Index(name = "idx_mock_attempt_questions_question_id", value = ["question_id"]),
    ],
)
data class MockAttemptQuestionEntity(
    @ColumnInfo(name = "attempt_id")
    val attemptId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "section_index")
    val sectionIndex: Int,
    @ColumnInfo(name = "section_title")
    val sectionTitle: String,
    @ColumnInfo(name = "question_id")
    val questionId: String,
)

@Entity(
    tableName = "mock_attempt_answers",
    primaryKeys = ["attempt_id", "question_id"],
    foreignKeys = [
        ForeignKey(
            entity = MockExamAttemptEntity::class,
            parentColumns = ["attempt_id"],
            childColumns = ["attempt_id"],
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
        Index(name = "idx_mock_attempt_answers_question_id", value = ["question_id"]),
    ],
)
data class MockAttemptAnswerEntity(
    @ColumnInfo(name = "attempt_id")
    val attemptId: String,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "selected_option_id")
    val selectedOptionId: String?,
    @ColumnInfo(name = "is_marked_for_review")
    val isMarkedForReview: Boolean,
    @ColumnInfo(name = "visited")
    val visited: Boolean,
    @ColumnInfo(name = "answering_duration_ms")
    val answeringDurationMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

data class MockAttemptWithRelations(
    @Embedded
    val attempt: MockExamAttemptEntity,
    @Relation(
        parentColumn = "attempt_id",
        entityColumn = "attempt_id",
    )
    val sections: List<MockAttemptSectionEntity>,
    @Relation(
        parentColumn = "attempt_id",
        entityColumn = "attempt_id",
    )
    val questions: List<MockAttemptQuestionEntity>,
    @Relation(
        parentColumn = "attempt_id",
        entityColumn = "attempt_id",
    )
    val answers: List<MockAttemptAnswerEntity>,
)
