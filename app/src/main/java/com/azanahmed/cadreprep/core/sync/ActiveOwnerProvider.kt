package com.azanahmed.cadreprep.core.sync

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.model.OwnerScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface ActiveOwnerProvider {
    val activeOwnerId: StateFlow<String>

    fun currentOwnerId(): String

    suspend fun ensureInitialized(): String

    suspend fun switchActiveOwner(ownerId: String)
}

class RoomActiveOwnerProvider(
    private val accountDao: AccountDao,
    private val clock: AppClock,
) : ActiveOwnerProvider {

    private val mutex = Mutex()
    private var initialized = false

    private val _activeOwnerId = MutableStateFlow(OwnerScope.GUEST_OWNER_ID)
    override val activeOwnerId: StateFlow<String> = _activeOwnerId.asStateFlow()

    override fun currentOwnerId(): String = _activeOwnerId.value

    override suspend fun ensureInitialized(): String = mutex.withLock {
        if (initialized) return@withLock _activeOwnerId.value
        val profiles = accountDao.getAllProfiles()
        val now = clock.nowEpochMs()
        if (profiles.none { it.ownerId == OwnerScope.GUEST_OWNER_ID }) {
            accountDao.upsertProfile(
                LocalAccountProfileEntity(
                    ownerId = OwnerScope.GUEST_OWNER_ID,
                    firebaseUid = null,
                    displayName = "Guest Candidate",
                    email = null,
                    photoUrl = null,
                    isGuest = true,
                    isActive = profiles.none { it.isActive },
                    lastSignedInEpochMs = null,
                    lastSyncedEpochMs = null,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                ),
            )
        }
        val active = accountDao.getAllProfiles().firstOrNull { it.isActive }
        val resolved = active?.ownerId ?: OwnerScope.GUEST_OWNER_ID.also {
            accountDao.setActiveOwner(it)
        }
        _activeOwnerId.value = resolved
        initialized = true
        resolved
    }

    override suspend fun switchActiveOwner(ownerId: String) {
        mutex.withLock {
            val now = clock.nowEpochMs()
            if (ownerId == OwnerScope.GUEST_OWNER_ID && accountDao.getProfile(OwnerScope.GUEST_OWNER_ID) == null) {
                accountDao.upsertProfile(
                    LocalAccountProfileEntity(
                        ownerId = OwnerScope.GUEST_OWNER_ID,
                        firebaseUid = null,
                        displayName = "Guest Candidate",
                        email = null,
                        photoUrl = null,
                        isGuest = true,
                        isActive = true,
                        lastSignedInEpochMs = null,
                        lastSyncedEpochMs = null,
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now,
                    ),
                )
            }
            accountDao.setActiveOwner(ownerId)
            _activeOwnerId.value = ownerId
            initialized = true
        }
    }
}
