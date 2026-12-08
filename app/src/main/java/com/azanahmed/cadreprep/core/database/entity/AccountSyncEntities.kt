package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.ContentPackType
import com.azanahmed.cadreprep.core.model.MergeStatus
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import com.azanahmed.cadreprep.core.model.SyncOperationType

@Entity(
    tableName = "local_account_profiles",
    indices = [
        Index(name = "idx_lap_active", value = ["is_active"]),
        Index(name = "idx_lap_firebase_uid", value = ["firebase_uid"]),
    ],
)
data class LocalAccountProfileEntity(
    @PrimaryKey
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "firebase_uid")
    val firebaseUid: String?,
    @ColumnInfo(name = "display_name")
    val displayName: String?,
    @ColumnInfo(name = "email")
    val email: String?,
    @ColumnInfo(name = "photo_url")
    val photoUrl: String?,
    @ColumnInfo(name = "is_guest")
    val isGuest: Boolean,
    @ColumnInfo(name = "is_active")
    val isActive: Boolean,
    @ColumnInfo(name = "last_signed_in_epoch_ms")
    val lastSignedInEpochMs: Long?,
    @ColumnInfo(name = "last_synced_epoch_ms")
    val lastSyncedEpochMs: Long?,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(tableName = "account_preferences")
data class AccountPreferenceEntity(
    @PrimaryKey
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "onboarding_completed")
    val onboardingCompleted: Boolean,
    @ColumnInfo(name = "selected_exam_ids_csv")
    val selectedExamIdsCsv: String,
    @ColumnInfo(name = "daily_question_target")
    val dailyQuestionTarget: Int,
    @ColumnInfo(name = "wifi_only_downloads")
    val wifiOnlyDownloads: Boolean = true,
    @ColumnInfo(name = "cloud_sync_enabled")
    val cloudSyncEnabled: Boolean = true,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "last_synced_updated_at_epoch_ms")
    val lastSyncedUpdatedAtEpochMs: Long? = null,
)

@Entity(
    tableName = "pending_sync_ops",
    indices = [
        Index(
            name = "idx_pso_owner_entity_unique",
            value = ["owner_id", "entity_type", "entity_id"],
            unique = true,
        ),
        Index(
            name = "idx_pso_owner_status_retry",
            value = ["owner_id", "status", "next_retry_at_epoch_ms"],
        ),
    ],
)
data class PendingSyncOpEntity(
    @PrimaryKey
    @ColumnInfo(name = "op_id")
    val opId: String,
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "entity_type")
    val entityType: SyncEntityType,
    @ColumnInfo(name = "entity_id")
    val entityId: String,
    @ColumnInfo(name = "operation_type")
    val operationType: SyncOperationType,
    @ColumnInfo(name = "payload_json")
    val payloadJson: String,
    @ColumnInfo(name = "idempotency_key")
    val idempotencyKey: String,
    @ColumnInfo(name = "status")
    val status: SyncOpStatus,
    @ColumnInfo(name = "retry_count")
    val retryCount: Int,
    @ColumnInfo(name = "last_error")
    val lastError: String?,
    @ColumnInfo(name = "created_at_epoch_ms")
    val createdAtEpochMs: Long,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
    @ColumnInfo(name = "next_retry_at_epoch_ms")
    val nextRetryAtEpochMs: Long,
)

@Entity(tableName = "sync_state")
data class SyncStateEntity(
    @PrimaryKey
    @ColumnInfo(name = "owner_id")
    val ownerId: String = OwnerScope.GUEST_OWNER_ID,
    @ColumnInfo(name = "last_successful_sync_epoch_ms")
    val lastSuccessfulSyncEpochMs: Long? = null,
    @ColumnInfo(name = "last_attempt_sync_epoch_ms")
    val lastAttemptSyncEpochMs: Long? = null,
    @ColumnInfo(name = "last_cursor_epoch_ms")
    val lastCursorEpochMs: Long = 0L,
    @ColumnInfo(name = "last_error")
    val lastError: String? = null,
    @ColumnInfo(name = "merge_status")
    val mergeStatus: MergeStatus = MergeStatus.NONE,
    @ColumnInfo(name = "merge_source_guest_id")
    val mergeSourceGuestId: String? = null,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long = 0L,
)

@Entity(
    tableName = "content_packs",
    indices = [
        Index(name = "idx_cp_install_state", value = ["install_state", "updated_at_epoch_ms"]),
    ],
)
data class ContentPackEntity(
    @PrimaryKey
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "title")
    val title: String,
    @ColumnInfo(name = "description")
    val description: String,
    @ColumnInfo(name = "pack_type")
    val packType: ContentPackType,
    @ColumnInfo(name = "is_free")
    val isFree: Boolean,
    @ColumnInfo(name = "remote_latest_version")
    val remoteLatestVersion: Int,
    @ColumnInfo(name = "installed_version")
    val installedVersion: Int,
    @ColumnInfo(name = "download_url")
    val downloadUrl: String,
    @ColumnInfo(name = "sha256")
    val sha256: String,
    @ColumnInfo(name = "size_bytes")
    val sizeBytes: Long,
    @ColumnInfo(name = "question_count")
    val questionCount: Int,
    @ColumnInfo(name = "blueprint_count")
    val blueprintCount: Int,
    @ColumnInfo(name = "install_state")
    val installState: ContentPackInstallState,
    @ColumnInfo(name = "progress_percent")
    val progressPercent: Int,
    @ColumnInfo(name = "local_file_path")
    val localFilePath: String?,
    @ColumnInfo(name = "last_error")
    val lastError: String?,
    @ColumnInfo(name = "installed_at_epoch_ms")
    val installedAtEpochMs: Long?,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)

@Entity(
    tableName = "question_snapshots",
    primaryKeys = ["question_id", "content_version"],
    indices = [
        Index(name = "idx_qs_pack_id", value = ["pack_id"]),
    ],
)
data class QuestionSnapshotEntity(
    @ColumnInfo(name = "question_id")
    val questionId: String,
    @ColumnInfo(name = "content_version")
    val contentVersion: Int,
    @ColumnInfo(name = "pack_id")
    val packId: String,
    @ColumnInfo(name = "statement")
    val statement: String,
    @ColumnInfo(name = "options_json")
    val optionsJson: String,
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
    val difficulty: String,
    @ColumnInfo(name = "source_reference")
    val sourceReference: String,
    @ColumnInfo(name = "source_title")
    val sourceTitle: String,
    @ColumnInfo(name = "source_location")
    val sourceLocation: String?,
    @ColumnInfo(name = "verification_status")
    val verificationStatus: String,
    @ColumnInfo(name = "publication_status")
    val publicationStatus: String,
    @ColumnInfo(name = "captured_at_epoch_ms")
    val capturedAtEpochMs: Long,
)
