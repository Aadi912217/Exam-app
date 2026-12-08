package com.azanahmed.cadreprep.feature.account.data

import android.content.Context
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.dao.SyncDao
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.model.AccountMergeReport
import com.azanahmed.cadreprep.core.model.AccountProfile
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.MergeChoice
import com.azanahmed.cadreprep.core.model.MergeStatus
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PendingGuestMergePrompt
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncScheduler
import com.azanahmed.cadreprep.feature.account.domain.AccountDeletionUseCase
import com.azanahmed.cadreprep.feature.account.domain.AccountMergeUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

sealed interface SignInFlowOutcome {
    data class SignedIn(
        val ownerId: String,
        val profile: AccountProfile,
    ) : SignInFlowOutcome

    data class MergeConsentRequired(
        val prompt: PendingGuestMergePrompt,
    ) : SignInFlowOutcome

    data object Cancelled : SignInFlowOutcome

    data class Failed(val message: String) : SignInFlowOutcome
}

@OptIn(ExperimentalCoroutinesApi::class)
class AccountRepository(
    private val accountDao: AccountDao,
    private val syncDao: SyncDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val googleAuthGateway: GoogleAuthGateway,
    private val accountMergeUseCase: AccountMergeUseCase,
    private val accountDeletionUseCase: AccountDeletionUseCase,
    private val syncScheduler: SyncScheduler,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    private val _pendingMergePrompt = MutableStateFlow<PendingGuestMergePrompt?>(null)
    val pendingMergePrompt: StateFlow<PendingGuestMergePrompt?> = _pendingMergePrompt.asStateFlow()

    val isGoogleAuthConfigured: Boolean
        get() = googleAuthGateway.isConfigured

    fun observeActiveAccountProfile(): Flow<AccountProfile> =
        flow {
            activeOwnerProvider.ensureInitialized()
            emit(Unit)
        }.flatMapLatest {
            activeOwnerProvider.activeOwnerId.flatMapLatest { ownerId ->
                accountDao.observeProfile(ownerId).map { entity ->
                    entity?.toAccountProfile() ?: AccountProfile(
                        ownerId = ownerId,
                        firebaseUid = OwnerScope.extractFirebaseUid(ownerId),
                        isGuest = OwnerScope.isGuest(ownerId),
                    )
                }
            }
        }.flowOn(dispatchers.io)

    suspend fun beginGoogleSignIn(activityContext: Context): SignInFlowOutcome =
        withContext(dispatchers.io) {
            when (val result = googleAuthGateway.signInInteractive(activityContext)) {
                GoogleSignInAttemptResult.Cancelled -> SignInFlowOutcome.Cancelled
                is GoogleSignInAttemptResult.Failure -> SignInFlowOutcome.Failed(result.message)
                is GoogleSignInAttemptResult.Success -> {
                    val user = result.user
                    val targetOwnerId = OwnerScope.forFirebaseUid(user.uid)
                    val guestSummary = accountMergeUseCase.inspectGuestData()
                    val existingTargetSyncState = syncDao.getSyncState(targetOwnerId)
                    val shouldAskMerge = guestSummary.hasAnyGuestData &&
                        existingTargetSyncState?.mergeStatus != MergeStatus.COMPLETED

                    if (shouldAskMerge) {
                        val prompt = PendingGuestMergePrompt(
                            firebaseUid = user.uid,
                            targetOwnerId = targetOwnerId,
                            displayName = user.displayName,
                            email = user.email,
                            photoUrl = user.photoUrl,
                            guestSummary = guestSummary,
                        )
                        _pendingMergePrompt.value = prompt
                        SignInFlowOutcome.MergeConsentRequired(prompt)
                    } else {
                        val profile = activateSignedInUser(user)
                        syncScheduler.triggerImmediateSync(forceRetryFailed = false)
                        SignInFlowOutcome.SignedIn(targetOwnerId, profile)
                    }
                }
            }
        }

    suspend fun resolvePendingGuestMerge(
        choice: MergeChoice,
        activityContext: Context? = null,
    ): Result<AccountMergeReport?> = withContext(dispatchers.io) {
        val prompt = _pendingMergePrompt.value
            ?: return@withContext Result.failure(IllegalStateException("No pending account merge prompt."))

        when (choice) {
            MergeChoice.CANCEL -> {
                _pendingMergePrompt.value = null
                googleAuthGateway.signOut(activityContext)
                activeOwnerProvider.switchActiveOwner(OwnerScope.GUEST_OWNER_ID)
                Result.success(null)
            }

            MergeChoice.SIGN_IN_FRESH_NO_MERGE -> {
                val user = AuthenticatedGoogleUser(
                    uid = prompt.firebaseUid,
                    displayName = prompt.displayName,
                    email = prompt.email,
                    photoUrl = prompt.photoUrl,
                )
                activateSignedInUser(user)
                _pendingMergePrompt.value = null
                syncScheduler.triggerImmediateSync(forceRetryFailed = false)
                Result.success(null)
            }

            MergeChoice.MERGE_GUEST_DATA -> {
                val user = AuthenticatedGoogleUser(
                    uid = prompt.firebaseUid,
                    displayName = prompt.displayName,
                    email = prompt.email,
                    photoUrl = prompt.photoUrl,
                )
                activateSignedInUser(user, switchOwnerImmediately = false)
                val mergeResult = accountMergeUseCase.mergeGuestIntoAccount(prompt.targetOwnerId)
                if (mergeResult.isFailure) {
                    return@withContext Result.failure(
                        mergeResult.exceptionOrNull() ?: IllegalStateException("Failed to merge guest workspace."),
                    )
                }
                activeOwnerProvider.switchActiveOwner(prompt.targetOwnerId)
                _pendingMergePrompt.value = null
                syncScheduler.triggerImmediateSync(forceRetryFailed = false)
                Result.success(mergeResult.getOrNull())
            }
        }
    }

    suspend fun signOut(activityContext: Context? = null) {
        withContext(dispatchers.io + NonCancellable) {
            _pendingMergePrompt.value = null
            activeOwnerProvider.switchActiveOwner(OwnerScope.GUEST_OWNER_ID)
            googleAuthGateway.signOut(activityContext)
        }
    }

    suspend fun deleteActiveAccount(activityContext: Context): Result<Unit> = try {
        _pendingMergePrompt.value = null
        accountDeletionUseCase.deleteActiveGoogleAccount(activityContext)
    } catch (ce: CancellationException) {
        throw ce
    } catch (e: Exception) {
        Result.failure(e)
    }

    private suspend fun activateSignedInUser(
        user: AuthenticatedGoogleUser,
        switchOwnerImmediately: Boolean = true,
    ): AccountProfile {
        val now = clock.nowEpochMs()
        val ownerId = OwnerScope.forFirebaseUid(user.uid)
        val existing = accountDao.getProfile(ownerId)
        val profileEntity = LocalAccountProfileEntity(
            ownerId = ownerId,
            firebaseUid = user.uid,
            displayName = user.displayName ?: existing?.displayName,
            email = user.email ?: existing?.email,
            photoUrl = user.photoUrl ?: existing?.photoUrl,
            isGuest = false,
            isActive = true,
            lastSignedInEpochMs = now,
            lastSyncedEpochMs = existing?.lastSyncedEpochMs,
            createdAtEpochMs = existing?.createdAtEpochMs ?: now,
            updatedAtEpochMs = now,
        )
        accountDao.upsertProfile(profileEntity)
        if (accountDao.getPreferences(ownerId) == null) {
            val guestPrefs = accountDao.getPreferences(OwnerScope.GUEST_OWNER_ID)
            accountDao.upsertPreferences(
                AccountPreferenceEntity(
                    ownerId = ownerId,
                    onboardingCompleted = guestPrefs?.onboardingCompleted ?: true,
                    selectedExamIdsCsv = "",
                    dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
                    wifiOnlyDownloads = guestPrefs?.wifiOnlyDownloads ?: true,
                    cloudSyncEnabled = true,
                    updatedAtEpochMs = now,
                ),
            )
        }
        if (syncDao.getSyncState(ownerId) == null) {
            syncDao.upsertSyncState(
                SyncStateEntity(
                    ownerId = ownerId,
                    updatedAtEpochMs = now,
                ),
            )
        }
        if (switchOwnerImmediately) {
            activeOwnerProvider.switchActiveOwner(ownerId)
        }
        return profileEntity.toAccountProfile()
    }

    private fun LocalAccountProfileEntity.toAccountProfile(): AccountProfile =
        AccountProfile(
            ownerId = ownerId,
            firebaseUid = firebaseUid,
            displayName = displayName,
            email = email,
            photoUrl = photoUrl,
            isGuest = isGuest,
            lastSignedInEpochMs = lastSignedInEpochMs,
            lastSyncedEpochMs = lastSyncedEpochMs,
        )
}
