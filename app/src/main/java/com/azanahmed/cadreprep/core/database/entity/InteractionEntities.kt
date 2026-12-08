package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus

@Entity(
    tableName = "bookmarks",
    primaryKeys = ["owner_id", "question_id"],
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(name = "idx_bookmarks_owner_active_created", value = ["owner_id", "is_deleted", "created_at_epoch_ms"]),
        Index(name = "idx_bookmarks_question_id", value = ["question_id"]),
    ],
)
data class BookmarkEntity(
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "is_deleted", defaultValue = "0")
    val isDeleted: Boolean = false,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = createdAtEpochMs,
)

data class BookmarkWithQuestion(
    @Embedded
    val bookmark: BookmarkEntity,
    @Relation(
        entity = QuestionEntity::class,
        parentColumn = "question_id",
        entityColumn = "question_id",
    )
    val questionDetails: QuestionWithRelations?,
)

@Entity(
    tableName = "question_reports",
    foreignKeys = [
        ForeignKey(
            entity = QuestionEntity::class,
            parentColumns = ["question_id"],
            childColumns = ["question_id"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index(value = ["question_id", "created_at_epoch_ms"]),
        Index(value = ["local_status"]),
        Index(name = "idx_qr_owner_question_created", value = ["owner_id", "question_id", "created_at_epoch_ms"]),
        Index(name = "idx_qr_owner_status", value = ["owner_id", "local_status"]),
    ],
)
data class QuestionReportEntity(
    @PrimaryKey
    @ColumnInfo(name = "report_id")
    val reportId: String,
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "content_version")
    val contentVersion: Int,
    @ColumnInfo(name = "report_type")
    val reportType: QuestionReportReason,
    @ColumnInfo(name = "details")
    val details: String,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "local_status")
    val localStatus: ReportLocalStatus,
    @ColumnInfo(name = "owner_id", defaultValue = "'guest_local'")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "synced_at_epoch_ms")
    val syncedAtEpochMs: Long? = null,
    @ColumnInfo(name = "remote_doc_id")
    val remoteDocId: String? = null,
    @ColumnInfo(name = "updated_at_epoch_ms", defaultValue = "0")
    val updatedAtEpochMs: Long = createdAtEpochMs,
)

@Entity(tableName = "seed_metadata")
data class SeedMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "seed_version")
    val seedVersion: Int,
    @ColumnInfo(name = "pack_type")
    val packType: String,
    @ColumnInfo(name = "imported_at_epoch_ms")
    val importedAtEpochMs: Long,
    @ColumnInfo(name = "record_counts_summary")
    val recordCountsSummary: String,
    @ColumnInfo(name = "checksum_sha256")
    val checksumSha256: String,
)

@Entity(tableName = "installed_content_metadata")
data class InstalledContentMetadataEntity(
    @PrimaryKey
    @ColumnInfo(name = "content_key")
    val contentKey: String,
    @ColumnInfo(name = "version")
    val version: Int,
    @ColumnInfo(name = "source_asset")
    val sourceAsset: String,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "item_count")
    val itemCount: Int,
    @ColumnInfo(name = "pack_type", defaultValue = "'QUESTIONS'")
    val packType: String = "QUESTIONS",
    @ColumnInfo(name = "sha256", defaultValue = "''")
    val sha256: String = "",
    @ColumnInfo(name = "size_bytes", defaultValue = "0")
    val sizeBytes: Long = 0L,
    @ColumnInfo(name = "install_state", defaultValue = "'INSTALLED'")
    val installState: String = "INSTALLED",
)
