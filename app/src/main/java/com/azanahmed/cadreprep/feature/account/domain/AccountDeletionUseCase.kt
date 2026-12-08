package com.azanahmed.cadreprep.feature.account.domain

import android.content.Context
import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.dao.OwnerDataDao
import com.azanahmed.cadreprep.core.database.dao.SyncDao
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.RemoteSyncGateway
import com.azanahmed.cadreprep.feature.account.data.GoogleAuthGateway
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

class AccountDeletionUseCase(
    private val database: CadrePrepDatabase,
    private val accountDao: AccountDao,
    private val syncDao: SyncDao,
    private val ownerDataDao: OwnerDataDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val googleAuthGateway: GoogleAuthGateway,
    private val remoteSyncGateway: RemoteSyncGateway,
    private val dispatchers: AppDispatchers,
) {

    suspend fun deleteActiveGoogleAccount(activityContext: Context): Result<Unit> =
        withContext(dispatchers.io) {
            val ownerId = activeOwnerProvider.ensureInitialized()
            val uid = OwnerScope.extractFirebaseUid(ownerId)
                ?: return@withContext Result.failure(IllegalStateException("Guest workspace cannot be deleted as a cloud account."))

            try {
                // 1. Fresh Google re-authentication required before destructive delete
                val reauth = googleAuthGateway.reauthenticateInteractive(activityContext)
                if (reauth.isFailure) {
                    return@withContext Result.failure(
                        reauth.exceptionOrNull() ?: IllegalStateException("Google verification required before deleting account."),
                    )
                }
                val verifiedUser = reauth.getOrThrow()
                if (verifiedUser.uid != uid) {
                    return@withContext Result.failure(
                        IllegalStateException("Selected Google account does not match the signed-in CadrePrep account."),
                    )
                }

                // 2. Delete all private Firestore subcollections and user profile doc
                val cloudDelete = remoteSyncGateway.deleteAllUserCloudData(uid)
                if (cloudDelete.isFailure) {
                    return@withContext Result.failure(
                        cloudDelete.exceptionOrNull() ?: IllegalStateException("Could not erase cloud data. Check internet connection and retry."),
                    )
                }

                // 3. Delete Firebase Auth account record
                val authDelete = googleAuthGateway.deleteRemoteAuthUser()
                if (authDelete.isFailure) {
                    return@withContext Result.failure(
                        authDelete.exceptionOrNull() ?: IllegalStateException("Could not complete Firebase account deletion."),
                    )
                }

                // 4. Purge local Room account data cleanly and switch back to Guest
                withContext(NonCancellable) {
                    database.withTransaction {
                        ownerDataDao.purgeAllLocalDataForOwner(ownerId)
                        syncDao.deleteAllOpsForOwner(ownerId)
                        syncDao.deleteSyncState(ownerId)
                        accountDao.deletePreferences(ownerId)
                        accountDao.deleteProfile(ownerId)
                    }
                    activeOwnerProvider.switchActiveOwner(OwnerScope.GUEST_OWNER_ID)
                    googleAuthGateway.signOut(activityContext)
                }

                Result.success(Unit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}
