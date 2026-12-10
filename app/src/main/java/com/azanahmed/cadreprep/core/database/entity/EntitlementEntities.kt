package com.azanahmed.cadreprep.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.VerificationSource

@Entity(
    tableName = "user_entitlements_cache",
    primaryKeys = ["owner_id", "entitlement_id"],
    indices = [
        Index(name = "idx_uec_owner_status", value = ["owner_id", "status"]),
        Index(name = "idx_uec_owner_expires", value = ["owner_id", "expires_at_epoch_ms"]),
    ],
)
data class EntitlementCacheEntity(
    @ColumnInfo(name = "owner_id")
    val ownerId: String,
    @ColumnInfo(name = "entitlement_id")
    val entitlementId: String,
    @ColumnInfo(name = "product_id")
    val productId: String,
    @ColumnInfo(name = "tier")
    val tier: EntitlementTier,
    @ColumnInfo(name = "status")
    val status: EntitlementStatus,
    @ColumnInfo(name = "verification_source")
    val verificationSource: VerificationSource,
    @ColumnInfo(name = "expires_at_epoch_ms")
    val expiresAtEpochMs: Long?,
    @ColumnInfo(name = "grace_until_epoch_ms")
    val graceUntilEpochMs: Long?,
    @ColumnInfo(name = "last_verified_at_epoch_ms")
    val lastVerifiedAtEpochMs: Long,
    @ColumnInfo(name = "is_verified_server_record")
    val isVerifiedServerRecord: Boolean,
    @ColumnInfo(name = "updated_at_epoch_ms")
    val updatedAtEpochMs: Long,
)
