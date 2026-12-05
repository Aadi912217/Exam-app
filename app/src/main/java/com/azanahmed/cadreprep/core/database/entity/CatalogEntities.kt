package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus

@Entity(
    tableName = "examination_authorities",
    indices = [
        Index(value = ["category"]),
        Index(value = ["display_order"]),
    ],
)
data class ExaminationAuthorityEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "short_name")
    val shortName: String,
    @ColumnInfo(name = "full_name")
    val fullName: String,
    @ColumnInfo(name = "category")
    val category: ExamCategory,
    @ColumnInfo(name = "classification_label")
    val classificationLabel: String,
    @ColumnInfo(name = "is_official_commission")
    val isOfficialCommission: Boolean,
    @ColumnInfo(name = "summary")
    val summary: String,
    @ColumnInfo(name = "verification_notice")
    val verificationNotice: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
)

@Entity(
    tableName = "authority_sources",
    primaryKeys = ["authority_id", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = ExaminationAuthorityEntity::class,
            parentColumns = ["id"],
            childColumns = ["authority_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["authority_id"])],
)
data class AuthoritySourceEntity(
    @ColumnInfo(name = "authority_id")
    val authorityId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "label")
    val label: String,
    @ColumnInfo(name = "url")
    val url: String,
    @ColumnInfo(name = "description")
    val description: String,
)

data class AuthorityWithSources(
    @Embedded
    val authority: ExaminationAuthorityEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "authority_id",
    )
    val sources: List<AuthoritySourceEntity>,
)

@Entity(
    tableName = "exams",
    foreignKeys = [
        ForeignKey(
            entity = ExaminationAuthorityEntity::class,
            parentColumns = ["id"],
            childColumns = ["authority_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["authority_id"]),
        Index(value = ["display_order"]),
    ],
)
data class ExamEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,
    @ColumnInfo(name = "authority_id")
    val authorityId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "category_tag")
    val categoryTag: String,
    @ColumnInfo(name = "target_candidates")
    val targetCandidates: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "pattern_verification_status")
    val patternVerificationStatus: PatternVerificationStatus,
    @ColumnInfo(name = "official_source_url")
    val officialSourceUrl: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
)

@Entity(
    tableName = "exam_focus_areas",
    primaryKeys = ["exam_id", "order_index"],
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["exam_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["exam_id"])],
)
data class ExamFocusAreaEntity(
    @ColumnInfo(name = "exam_id")
    val examId: String,
    @ColumnInfo(name = "order_index")
    val orderIndex: Int,
    @ColumnInfo(name = "focus_area")
    val focusArea: String,
)

data class ExamWithFocusAreas(
    @Embedded
    val exam: ExamEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "exam_id",
    )
    val focusAreas: List<ExamFocusAreaEntity>,
)

@Entity(
    tableName = "subjects",
    indices = [
        Index(value = ["display_order"]),
        Index(value = ["active"]),
    ],
)
data class SubjectEntity(
    @PrimaryKey
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
    @ColumnInfo(name = "supports_temporal_expiry")
    val supportsTemporalExpiry: Boolean,
    @ColumnInfo(name = "active")
    val active: Boolean,
)

@Entity(
    tableName = "topics",
    foreignKeys = [
        ForeignKey(
            entity = SubjectEntity::class,
            parentColumns = ["subject_id"],
            childColumns = ["subject_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["subject_id", "display_order"]),
        Index(value = ["active"]),
    ],
)
data class TopicEntity(
    @PrimaryKey
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "name")
    val name: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "display_order")
    val displayOrder: Int,
    @ColumnInfo(name = "active")
    val active: Boolean,
)

@Entity(
    tableName = "exam_configurations",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["exam_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["exam_id"])],
)
data class ExamConfigurationEntity(
    @PrimaryKey
    @ColumnInfo(name = "config_id")
    val configId: String,
    @ColumnInfo(name = "exam_id")
    val examId: String,
    @ColumnInfo(name = "duration_minutes")
    val durationMinutes: Int,
    @ColumnInfo(name = "total_questions")
    val totalQuestions: Int,
    @ColumnInfo(name = "marks_per_correct")
    val marksPerCorrect: Double,
    @ColumnInfo(name = "negative_marking_enabled")
    val negativeMarkingEnabled: Boolean,
    @ColumnInfo(name = "negative_marks_per_wrong")
    val negativeMarksPerWrong: Double,
    @ColumnInfo(name = "passing_percentage")
    val passingPercentage: Double?,
    @ColumnInfo(name = "official_source_url")
    val officialSourceUrl: String,
    @ColumnInfo(name = "last_verified_at_epoch_ms")
    val lastVerifiedAtEpochMs: Long,
)

@Entity(
    tableName = "syllabi",
    foreignKeys = [
        ForeignKey(
            entity = ExamEntity::class,
            parentColumns = ["id"],
            childColumns = ["exam_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index(value = ["exam_id"])],
)
data class SyllabusEntity(
    @PrimaryKey
    @ColumnInfo(name = "syllabus_id")
    val syllabusId: String,
    @ColumnInfo(name = "exam_id")
    val examId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "is_official_syllabus")
    val isOfficialSyllabus: Boolean,
    @ColumnInfo(name = "official_source_url")
    val officialSourceUrl: String?,
    @ColumnInfo(name = "last_verified_at_epoch_ms")
    val lastVerifiedAtEpochMs: Long?,
)

@Entity(
    tableName = "syllabus_entries",
    primaryKeys = ["syllabus_id", "subject_id", "topic_id"],
    foreignKeys = [
        ForeignKey(
            entity = SyllabusEntity::class,
            parentColumns = ["syllabus_id"],
            childColumns = ["syllabus_id"],
            onDelete = ForeignKey.CASCADE,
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
        Index(value = ["subject_id"]),
        Index(value = ["topic_id"]),
    ],
)
data class SyllabusEntryEntity(
    @ColumnInfo(name = "syllabus_id")
    val syllabusId: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String,
    @ColumnInfo(name = "topic_id")
    val topicId: String,
    @ColumnInfo(name = "weightage_percent")
    val weightagePercent: Double?,
    @ColumnInfo(name = "weightage_verified")
    val weightageVerified: Boolean,
    @ColumnInfo(name = "notes")
    val notes: String?,
)
