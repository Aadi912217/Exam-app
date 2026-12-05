package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionMappingType
import com.azanahmed.cadreprep.core.model.VerificationStatus

@Entity(
    tableName = "questions",
    foreignKeys = [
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
        Index(value = ["subject_id", "topic_id"]),
        Index(value = ["topic_id"]),
        Index(value = ["difficulty"]),
        Index(value = ["verification_status", "publication_status"]),
        Index(value = ["pack_id"]),
        Index(value = ["normalized_stem_hash"], unique = true),
    ],
)
data class QuestionEntity(
    @PrimaryKey
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "statement")
    val statement: String,
    @ColumnInfo(name = "correct_option_id")
    val correctOptionId: String,
    @ColumnInfo(name = "explanation")
    val explanation: String,
    @ColumnInfo(name = "distractor_explanation")
    val distractorExplanation: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "difficulty")
    val difficulty: Difficulty,
    @ColumnInfo(name = "language")
    val language: String,
    @ColumnInfo(name = "source_reference")
    val sourceReference: String,
    @ColumnInfo(name = "source_title")
    val sourceTitle: String,
    @ColumnInfo(name = "source_location")
    val sourceLocation: String?,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: VerificationStatus,
    @ColumnInfo(name = "publication_status")
    val publicationStatus: PublicationStatus,
    @ColumnInfo(name = "content_version")
    val contentVersion: Int,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "last_verified_at_epoch_ms")
    val lastVerifiedAtEpochMs: Long,
    @ColumnInfo(name = "effective_date_epoch_ms")
    val effectiveDateEpochMs: Long?,
    @ColumnInfo(name = "published_at_epoch_ms")
    val publishedAtEpochMs: Long?,
    @ColumnInfo(name = "review_due_at_epoch_ms")
    val reviewDueAtEpochMs: Long?,
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "normalized_stem_hash")
    val normalizedStemHash: String,
)

@Entity(
    tableName = "question_options",
    primaryKeys = ["question_id", "option_id"],
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["question_id", "order_index"], unique = true),
    ],
)
data class QuestionOptionEntity(
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "option_id")
    val optionId: String,
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "text")
    val text: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
)

@Entity(
    tableName = "question_exam_links",
    primaryKeys = ["question_id", "exam_id"],
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["exam_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["exam_id"]),
    ],
)
data class QuestionExamLinkEntity(
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "exam_id")
    val examId: String,
    @ColumnInfo(name = "mapping_type")
    val mappingType: QuestionMappingType,
    @ColumnInfo(name = "source_reference")
    val sourceReference: String,
)

data class QuestionWithRelations(
    @Embedded
    val question: QuestionEntity,
    @Relation(
        parentColumn = "question_id",
        entityColumn = "question_id",
    )
    val options: List<QuestionOptionEntity>,
    @Relation(
        parentColumn = "question_id",
        entityColumn = "question_id",
    )
    val examLinks: List<QuestionExamLinkEntity>,
    @Relation(
        parentColumn = "subject_id",
        entityColumn = "subject_id",
    )
    val subject: SubjectEntity?,
    @Relation(
        parentColumn = "topic_id",
        entityColumn = "topic_id",
    )
    val topic: TopicEntity?,
)
