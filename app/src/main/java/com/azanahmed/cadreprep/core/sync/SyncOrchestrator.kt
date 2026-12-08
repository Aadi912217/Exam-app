package com.azanahmed.cadreprep.core.sync

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.azanahmed.cadreprep.CadrePrepApplication
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch

interface SyncScheduler {
    fun requestBackgroundSync(ownerId: String)
    suspend fun triggerImmediateSync(forceRetryFailed: Boolean = false): Result<SyncRunSummary>
}

class SyncOrchestrator(
    private val context: Context,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val accountDao: AccountDao,
    private val syncRepository: SyncRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val dispatchers: AppDispatchers,
) : SyncScheduler {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.io)

    fun startObservingConnectivity() {
        scope.launch {
            connectivityMonitor.isOnline
                .filter { it }
                .collect {
                    val ownerId = activeOwnerProvider.ensureInitialized()
                    if (!OwnerScope.isGuest(ownerId)) {
                        val prefs = accountDao.getPreferences(ownerId)
                        if (prefs?.cloudSyncEnabled != false) {
                            requestBackgroundSync(ownerId)
                        }
                    }
                }
        }
    }

    override fun requestBackgroundSync(ownerId: String) {
        if (OwnerScope.isGuest(ownerId)) return
        scope.launch {
            val prefs = accountDao.getPreferences(ownerId)
            if (prefs?.cloudSyncEnabled == false) return@launch
            enqueueWorkManagerSync()
        }
    }

    override suspend fun triggerImmediateSync(forceRetryFailed: Boolean): Result<SyncRunSummary> {
        val result = syncRepository.syncActiveAccount(forceRetryFailed = forceRetryFailed)
        if (result.isFailure || (result.getOrNull()?.pushedRetryableCount ?: 0) > 0) {
            val ownerId = activeOwnerProvider.currentOwnerId()
            if (!OwnerScope.isGuest(ownerId)) {
                enqueueWorkManagerSync()
            }
        }
        return result
    }

    private fun enqueueWorkManagerSync() {
        runCatching {
            val workManager = WorkManager.getInstance(context.applicationContext)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(constraints)
                .build()
            workManager.enqueueUniqueWork(
                UNIQUE_SYNC_WORK_NAME,
                ExistingWorkPolicy.KEEP,
                request,
            )
        }.onFailure {
            Log.w(TAG, "WorkManager sync scheduling skipped in current runtime", it)
        }
    }

    companion object {
        private const val TAG = "SyncOrchestrator"
        const val UNIQUE_SYNC_WORK_NAME = "cadreprep_cloud_sync"
    }
}

class SyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CadrePrepApplication
            ?: return Result.failure()
        val syncResult = app.appContainer.syncRepository.syncActiveAccount(forceRetryFailed = false)
        return if (syncResult.isSuccess) {
            val summary = syncResult.getOrNull()
            if ((summary?.pushedRetryableCount ?: 0) > 0) {
                Result.retry()
            } else {
                Result.success()
            }
        } else {
            Result.retry()
        }
    }
}
