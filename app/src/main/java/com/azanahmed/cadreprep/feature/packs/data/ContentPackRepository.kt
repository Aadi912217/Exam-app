package com.azanahmed.cadreprep.feature.packs.data

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.azanahmed.cadreprep.CadrePrepApplication
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.ContentPackDao
import com.azanahmed.cadreprep.core.database.entity.ContentPackEntity
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.ContentPackSummary
import com.azanahmed.cadreprep.core.model.ContentPackType
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.feature.packs.domain.PackRemovalUseCase
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ContentPackRepository(
    private val context: Context,
    private val contentPackDao: ContentPackDao,
    private val catalogDataSource: ContentPackCatalogDataSource,
    private val packDownloader: PackDownloader,
    private val packInstaller: PackInstaller,
    private val packRemovalUseCase: PackRemovalUseCase,
    private val preferencesRepository: PreferencesRepository,
    private val connectivityMonitor: ConnectivityMonitor,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    private val activeJobs = ConcurrentHashMap<String, Job>()

    fun observePacks(): Flow<List<ContentPackSummary>> =
        contentPackDao.observeAllPacks()
            .map { entities -> entities.map { it.toSummary() } }
            .flowOn(dispatchers.io)

    suspend fun refreshCatalog(): Result<Int> = withContext(dispatchers.io) {
        val result = catalogDataSource.fetchCatalogManifest()
        if (result.isFailure) {
            return@withContext Result.failure(
                result.exceptionOrNull() ?: IllegalStateException("Unable to fetch content catalog."),
            )
        }
        val manifest = result.getOrThrow()
        val now = clock.nowEpochMs()
        val toUpsert = manifest.packs.map { entry ->
            val existing = contentPackDao.getPack(entry.packId)
            val installedVer = existing?.installedVersion ?: 0
            val nextState = when {
                existing == null -> ContentPackInstallState.AVAILABLE
                existing.installState == ContentPackInstallState.DOWNLOADING ||
                    existing.installState == ContentPackInstallState.INSTALLING -> existing.installState
                installedVer > 0 && entry.latestVersion > installedVer -> ContentPackInstallState.UPDATE_AVAILABLE
                installedVer > 0 -> ContentPackInstallState.INSTALLED
                else -> ContentPackInstallState.AVAILABLE
            }
            ContentPackEntity(
                packId = entry.packId,
                title = entry.title,
                description = entry.description,
                packType = enumValues<ContentPackType>().firstOrNull { it.name == entry.packType }
                    ?: ContentPackType.QUESTIONS,
                isFree = entry.isFree,
                remoteLatestVersion = entry.latestVersion,
                installedVersion = installedVer,
                downloadUrl = entry.downloadUrl,
                sha256 = entry.sha256,
                sizeBytes = entry.sizeBytes,
                questionCount = entry.questionCount,
                blueprintCount = entry.blueprintCount,
                installState = nextState,
                progressPercent = if (nextState == ContentPackInstallState.INSTALLED) 100 else (existing?.progressPercent ?: 0),
                localFilePath = existing?.localFilePath,
                lastError = existing?.lastError,
                installedAtEpochMs = existing?.installedAtEpochMs,
                updatedAtEpochMs = now,
            )
        }
        if (toUpsert.isNotEmpty()) {
            contentPackDao.upsertPacks(toUpsert)
        }
        Result.success(toUpsert.size)
    }

    suspend fun downloadAndInstallPack(
        packId: String,
        enqueueBackgroundOnMetered: Boolean = false,
    ): Result<PackInstallResult> = withContext(dispatchers.io) {
        val pack = contentPackDao.getPack(packId)
            ?: return@withContext Result.failure(IllegalArgumentException("Content pack not found."))

        if (!pack.isFree) {
            return@withContext Result.failure(IllegalStateException("Only free verified packs are supported."))
        }

        val prefs = preferencesRepository.userPreferences.first()
        if (!connectivityMonitor.isNetworkConnected()) {
            val msg = "No internet connection available to download ${pack.title}."
            contentPackDao.updateInstallProgress(
                packId = packId,
                state = ContentPackInstallState.FAILED,
                progressPercent = 0,
                lastError = msg,
                updatedAtEpochMs = clock.nowEpochMs(),
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        if (prefs.wifiOnlyDownloads && !connectivityMonitor.isUnmeteredWifiConnected()) {
            if (enqueueBackgroundOnMetered) {
                scheduleBackgroundDownload(packId, wifiOnly = true)
            }
            val msg = "Wi-Fi Only Downloads is enabled. Connect to Wi-Fi or turn off Wi-Fi Only Downloads in Settings."
            contentPackDao.updateInstallProgress(
                packId = packId,
                state = ContentPackInstallState.FAILED,
                progressPercent = 0,
                lastError = msg,
                updatedAtEpochMs = clock.nowEpochMs(),
            )
            return@withContext Result.failure(IllegalStateException(msg))
        }

        var outcome: Result<PackInstallResult> = Result.failure(IllegalStateException("Download cancelled."))
        coroutineScope {
            val job = launch {
                try {
                    contentPackDao.updateInstallProgress(
                        packId = packId,
                        state = ContentPackInstallState.DOWNLOADING,
                        progressPercent = 0,
                        lastError = null,
                        updatedAtEpochMs = clock.nowEpochMs(),
                    )

                    val downloadResult = packDownloader.downloadPack(
                        packId = packId,
                        version = pack.remoteLatestVersion,
                        downloadUrl = pack.downloadUrl,
                        expectedSha256 = pack.sha256,
                        expectedSizeBytes = pack.sizeBytes,
                        onProgress = { pct ->
                            contentPackDao.updateInstallProgress(
                                packId = packId,
                                state = ContentPackInstallState.DOWNLOADING,
                                progressPercent = pct,
                                lastError = null,
                                updatedAtEpochMs = clock.nowEpochMs(),
                            )
                        },
                    )
                    if (downloadResult.isFailure) {
                        val err = downloadResult.exceptionOrNull()
                            ?: IllegalStateException("Failed to download content pack.")
                        contentPackDao.updateInstallProgress(
                            packId = packId,
                            state = ContentPackInstallState.FAILED,
                            progressPercent = 0,
                            lastError = err.message,
                            updatedAtEpochMs = clock.nowEpochMs(),
                        )
                        outcome = Result.failure(err)
                        return@launch
                    }

                    val downloadedFile = downloadResult.getOrThrow()
                    contentPackDao.updateInstallProgress(
                        packId = packId,
                        state = ContentPackInstallState.INSTALLING,
                        progressPercent = 95,
                        lastError = null,
                        updatedAtEpochMs = clock.nowEpochMs(),
                    )

                    val decompressed = packDownloader.readDecompressedPackJson(downloadedFile)
                    if (decompressed.isFailure) {
                        val err = decompressed.exceptionOrNull()
                            ?: IllegalStateException("Unable to decompress downloaded content pack.")
                        packDownloader.deleteLocalPackFile(downloadedFile.absolutePath)
                        contentPackDao.updateInstallProgress(
                            packId = packId,
                            state = ContentPackInstallState.FAILED,
                            progressPercent = 0,
                            lastError = err.message,
                            updatedAtEpochMs = clock.nowEpochMs(),
                        )
                        outcome = Result.failure(err)
                        return@launch
                    }

                    val installRes = packInstaller.installFromJson(
                        packJson = decompressed.getOrThrow(),
                        sourceUrl = pack.downloadUrl,
                        localFilePath = downloadedFile.absolutePath,
                        sha256 = pack.sha256,
                        sizeBytes = downloadedFile.length(),
                    )
                    if (installRes.isFailure) {
                        val err = installRes.exceptionOrNull()
                            ?: IllegalStateException("Pack validation failed during install.")
                        contentPackDao.updateInstallProgress(
                            packId = packId,
                            state = ContentPackInstallState.FAILED,
                            progressPercent = 0,
                            lastError = err.message,
                            updatedAtEpochMs = clock.nowEpochMs(),
                        )
                        outcome = Result.failure(err)
                        return@launch
                    }
                    outcome = installRes
                } catch (ce: CancellationException) {
                    val resetState = if (pack.installedVersion > 0) {
                        if (pack.remoteLatestVersion > pack.installedVersion) {
                            ContentPackInstallState.UPDATE_AVAILABLE
                        } else {
                            ContentPackInstallState.INSTALLED
                        }
                    } else {
                        ContentPackInstallState.AVAILABLE
                    }
                    contentPackDao.updateInstallProgress(
                        packId = packId,
                        state = resetState,
                        progressPercent = if (resetState == ContentPackInstallState.INSTALLED) 100 else 0,
                        lastError = null,
                        updatedAtEpochMs = clock.nowEpochMs(),
                    )
                    throw ce
                }
            }
            activeJobs[packId] = job
            try {
                job.join()
            } finally {
                activeJobs.remove(packId)
            }
        }
        outcome
    }

    suspend fun cancelDownload(packId: String) = withContext(dispatchers.io) {
        activeJobs[packId]?.cancel()
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork("pack_download_$packId")
        }
        val current = contentPackDao.getPack(packId) ?: return@withContext
        if (current.installState == ContentPackInstallState.DOWNLOADING ||
            current.installState == ContentPackInstallState.INSTALLING
        ) {
            val revert = if (current.installedVersion > 0) {
                ContentPackInstallState.INSTALLED
            } else {
                ContentPackInstallState.AVAILABLE
            }
            contentPackDao.updateInstallProgress(
                packId = packId,
                state = revert,
                progressPercent = if (revert == ContentPackInstallState.INSTALLED) 100 else 0,
                lastError = null,
                updatedAtEpochMs = clock.nowEpochMs(),
            )
        }
    }

    suspend fun removePack(packId: String): Result<Int> = packRemovalUseCase.removePack(packId)

    private fun scheduleBackgroundDownload(packId: String, wifiOnly: Boolean) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
                .build()
            val input = Data.Builder()
                .putString(PackDownloadWorker.KEY_PACK_ID, packId)
                .build()
            val req = OneTimeWorkRequestBuilder<PackDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(input)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                "pack_download_$packId",
                ExistingWorkPolicy.REPLACE,
                req,
            )
        }.onFailure {
            Log.w(TAG, "WorkManager pack download scheduling skipped", it)
        }
    }

    private fun ContentPackEntity.toSummary(): ContentPackSummary = ContentPackSummary(
        packId = packId,
        title = title,
        description = description,
        packType = packType,
        isFree = isFree,
        remoteLatestVersion = remoteLatestVersion,
        installedVersion = installedVersion,
        downloadUrl = downloadUrl,
        sha256 = sha256,
        sizeBytes = sizeBytes,
        questionCount = questionCount,
        blueprintCount = blueprintCount,
        installState = installState,
        progressPercent = progressPercent,
        lastError = lastError,
        installedAtEpochMs = installedAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
    )

    companion object {
        private const val TAG = "ContentPackRepo"
    }
}

class PackDownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val packId = inputData.getString(KEY_PACK_ID) ?: return Result.failure()
        val app = applicationContext as? CadrePrepApplication ?: return Result.failure()
        val result = app.appContainer.contentPackRepository.downloadAndInstallPack(
            packId = packId,
            enqueueBackgroundOnMetered = false,
        )
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    companion object {
        const val KEY_PACK_ID = "pack_id"
    }
}
