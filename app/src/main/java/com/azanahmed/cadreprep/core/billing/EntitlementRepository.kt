package com.azanahmed.cadreprep.core.billing

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.EntitlementDao
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import com.azanahmed.cadreprep.core.model.EntitlementStatus
import com.azanahmed.cadreprep.core.model.EntitlementSummary
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.VerificationSource
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.RemoteSyncGateway
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface EntitlementRepository {
    fun observeActiveEntitlements(): Flow<EntitlementSummary>

    suspend fun getActiveEntitlementSnapshot(): EntitlementSummary

    suspend fun refreshServerEntitlementsForActiveUser(): Result<EntitlementSummary>
}

class RoomEntitlementRepository(
    private val database: CadrePrepDatabase,
    private val entitlementDao: EntitlementDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val remoteSyncGateway: RemoteSyncGateway,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) : EntitlementRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeActiveEntitlements(): Flow<EntitlementSummary> =
        activeOwnerProvider.activeOwnerId
            .flatMapLatest { ownerId ->
                entitlementDao.observeEntitlementsForOwner(ownerId).map { entities ->
                    EntitlementValidator.evaluate(
                        ownerId = ownerId,
                        records = entities,
                        nowEpochMs = clock.nowEpochMs(),
                    )
                }
            }
            .flowOn(dispatchers.io)

    override suspend fun getActiveEntitlementSnapshot(): EntitlementSummary =
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            val records = entitlementDao.getEntitlementsForOwner(ownerId)
            EntitlementValidator.evaluate(
                ownerId = ownerId,
                records = records,
                nowEpochMs = clock.nowEpochMs(),
            )
        }

    override suspend fun refreshServerEntitlementsForActiveUser(): Result<EntitlementSummary> =
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            val uid = OwnerScope.extractFirebaseUid(ownerId)
            if (uid.isNullOrBlank()) {
                val guestSummary = EntitlementValidator.evaluate(
                    ownerId = ownerId,
                    records = entitlementDao.getEntitlementsForOwner(ownerId),
                    nowEpochMs = clock.nowEpochMs(),
                )
                return@withContext Result.success(guestSummary)
            }

            if (!remoteSyncGateway.isAvailable) {
                return@withContext Result.failure(
                    IllegalStateException("Cloud verification service unavailable offline."),
                )
            }

            val remoteResult = remoteSyncGateway.fetchUserEntitlements(uid)
            if (remoteResult.isFailure) {
                return@withContext Result.failure(
                    remoteResult.exceptionOrNull()
                        ?: IllegalStateException("Could not verify server entitlements."),
                )
            }

            val now = clock.nowEpochMs()
            val verifiedEntities = remoteResult.getOrThrow().mapNotNull { dto ->
                val isServerVerified = dto.verificationSource == VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED.name
                val mappedTier = enumValues<EntitlementTier>().firstOrNull { it.name == dto.tier }
                    ?: return@mapNotNull null
                val mappedStatus = when (dto.status) {
                    "ACTIVE" -> EntitlementStatus.ACTIVE
                    "GRACE_ACTIVE", "GRACE_PERIOD" -> EntitlementStatus.GRACE_PERIOD
                    "EXPIRED" -> EntitlementStatus.EXPIRED
                    "REVOKED" -> EntitlementStatus.REVOKED
                    else -> EntitlementStatus.UNVERIFIED_PENDING_BACKEND
                }
                val boundedGrace = dto.offlineGraceUntilEpochMs?.let { rawGrace ->
                    val cap = (dto.verifiedAtEpochMs.takeIf { it > 0L } ?: now) + EntitlementValidator.MAX_OFFLINE_GRACE_MS
                    minOf(rawGrace, cap)
                }
                EntitlementCacheEntity(
                    ownerId = ownerId,
                    entitlementId = dto.entitlementId,
                    productId = dto.productId,
                    tier = mappedTier,
                    status = mappedStatus,
                    verificationSource = if (isServerVerified) {
                        VerificationSource.GOOGLE_PLAY_SERVER_VERIFIED
                    } else {
                        VerificationSource.UNVERIFIED_CLIENT_CLAIM
                    },
                    expiresAtEpochMs = dto.expiresAtEpochMs,
                    graceUntilEpochMs = boundedGrace,
                    lastVerifiedAtEpochMs = dto.verifiedAtEpochMs.takeIf { it > 0L } ?: now,
                    isVerifiedServerRecord = isServerVerified,
                    updatedAtEpochMs = dto.updatedAtEpochMs.takeIf { it > 0L } ?: now,
                )
            }

            database.withTransaction {
                entitlementDao.replaceServerEntitlementsForOwner(
                    ownerId = ownerId,
                    entities = verifiedEntities,
                )
            }

            Result.success(
                EntitlementValidator.evaluate(
                    ownerId = ownerId,
                    records = verifiedEntities,
                    nowEpochMs = now,
                ),
            )
        }
}
