package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiOutputReportStatus

@Entity(
    tableName = "ai_saved_learning_artifacts",
    indices = [
        Index(
            name = "idx_asla_owner_type_updated",
            value = ["owner_id", "artifact_type", "updated_at_epoch_ms"],
        ),
    ],
)
data class AiSavedArtifactEntity(
    @PrimaryKey
    @ColumnInfo(name = "artifact_id")
    val artifactId: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "artifact_type")
    val artifactType: AiArtifactType,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String?,
    @ColumnInfo(name = "topic_id")
    val topicId: String?,
    @ColumnInfo(name = "content_json")
    val contentJson: String,
    @ColumnInfo(name = "summary_text")
    val summaryText: String,
    @ColumnInfo(name = "model_id")
    val modelId: String,
    @ColumnInfo(name = "prompt_version")
    val promptVersion: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "ai_output_reports",
    indices = [
        Index(
            name = "idx_aor_owner_created",
            value = ["owner_id", "created_at_epoch_ms"],
        ),
    ],
)
data class AiOutputReportEntity(
    @PrimaryKey
    @ColumnInfo(name = "report_id")
    val reportId: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "feature_surface")
    val featureSurface: AiOutputFeatureSurface,
    @ColumnInfo(name = "reason")
    val reason: AiOutputReportReason,
    @ColumnInfo(name = "sanitized_note")
    val sanitizedNote: String,
    @ColumnInfo(name = "subject_id")
    val subjectId: String?,
    @ColumnInfo(name = "topic_id")
    val topicId: String?,
    @ColumnInfo(name = "question_id")
    val questionId: String?,
    @ColumnInfo(name = "model_id")
    val modelId: String,
    @ColumnInfo(name = "prompt_version")
    val promptVersion: String,
    @ColumnInfo(name = "report_status")
    val reportStatus: AiOutputReportStatus,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)
