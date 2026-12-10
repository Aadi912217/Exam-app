package com.azanahmed.cadreprep.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import com.azanahmed.cadreprep.core.database.entity.EntitlementCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface EntitlementDao {

    @Query("SELECT * FROM user_entitlements_cache WHERE owner_id = :ownerId ORDER BY updated_at_epoch_ms DESC")
    fun observeEntitlementsForOwner(ownerId: String): Flow<List<EntitlementCacheEntity>>

    @Query("SELECT * FROM user_entitlements_cache WHERE owner_id = :ownerId ORDER BY updated_at_epoch_ms DESC")
    suspend fun getEntitlementsForOwner(ownerId: String): List<EntitlementCacheEntity>

    @Upsert
    suspend fun upsertEntitlements(entities: List<EntitlementCacheEntity>)

    @Query("DELETE FROM user_entitlements_cache WHERE owner_id = :ownerId")
    suspend fun deleteEntitlementsForOwner(ownerId: String)

    @Transaction
    suspend fun replaceServerEntitlementsForOwner(
        ownerId: String,
        entities: List<EntitlementCacheEntity>,
    ) {
        deleteEntitlementsForOwner(ownerId)
        if (entities.isNotEmpty()) {
            upsertEntitlements(entities)
        }
    }
}
