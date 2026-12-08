package com.azanahmed.cadreprep.feature.packs.domain

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.ContentPackDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.dao.SeedMetadataDao
import com.azanahmed.cadreprep.core.database.entity.QuestionSnapshotEntity
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import com.azanahmed.cadreprep.feature.packs.data.PackDownloader
import com.azanahmed.cadreprep.feature.packs.data.SnapshotOptionDto
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PackRemovalUseCase(
    private val database: CadrePrepDatabase,
    private val contentPackDao: ContentPackDao,
    private val questionDao: QuestionDao,
    private val seedMetadataDao: SeedMetadataDao,
    private val packDownloader: PackDownloader,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val syncOutboxWriter: SyncOutboxWriter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun removePack(packId: String): Result<Int> = withContext(dispatchers.io) {
        try {
            val pack = contentPackDao.getPack(packId)
                ?: return@withContext Result.failure(IllegalArgumentException("Content pack not found."))
            val now = clock.nowEpochMs()
            val ownerId = activeOwnerProvider.ensureInitialized()

            var deletedUnreferenced = 0
            database.withTransaction {
                val packQuestions = questionDao.getQuestionsByPackId(packId)
                val snapshotsToPreserve = packQuestions.map { entity ->
                    val full = questionDao.getQuestionWithRelationsById(entity.questionId)
                    val snapshotOptions = (full?.options ?: emptyList())
                        .sortedBy { it.orderIndex }
                        .map {
                            SnapshotOptionDto(
                                optionId = it.optionId,
                                label = it.label,
                                text = it.text,
                                orderIndex = it.orderIndex,
                            )
                        }
                    QuestionSnapshotEntity(
                        questionId = entity.questionId,
                        contentVersion = entity.contentVersion,
                        packId = entity.packId,
                        statement = entity.statement,
                        optionsJson = json.encodeToString(snapshotOptions),
                        correctOptionId = entity.correctOptionId,
                        explanation = entity.explanation,
                        distractorExplanation = entity.distractorExplanation,
                        subjectId = entity.subjectId,
                        topicId = entity.topicId,
                        difficulty = entity.difficulty.name,
                        sourceReference = entity.sourceReference,
                        sourceTitle = entity.sourceTitle,
                        sourceLocation = entity.sourceLocation,
                        verificationStatus = entity.verificationStatus.name,
                        publicationStatus = entity.publicationStatus.name,
                        capturedAtEpochMs = now,
                    )
                }
                if (snapshotsToPreserve.isNotEmpty()) {
                    contentPackDao.insertQuestionSnapshots(snapshotsToPreserve)
                }

                questionDao.retireAllQuestionsInPack(packId)
                deletedUnreferenced = questionDao.deleteUnreferencedQuestionsInPack(packId)

                contentPackDao.upsertPack(
                    pack.copy(
                        installedVersion = 0,
                        installState = ContentPackInstallState.REMOVED,
                        progressPercent = 0,
                        localFilePath = null,
                        lastError = null,
                        installedAtEpochMs = null,
                        updatedAtEpochMs = now,
                    ),
                )

                seedMetadataDao.getInstalledContentMetadata("content_pack_$packId")?.let { meta ->
                    seedMetadataDao.upsertInstalledContentMetadata(
                        meta.copy(
                            version = 0,
                            updatedAtEpochMs = now,
                            installState = ContentPackInstallState.REMOVED.name,
                        ),
                    )
                }

                if (!OwnerScope.isGuest(ownerId)) {
                    syncOutboxWriter.enqueuePackState(
                        ownerId = ownerId,
                        packId = packId,
                        installedVersion = 0,
                        installState = ContentPackInstallState.REMOVED.name,
                    )
                }
            }

            packDownloader.deleteLocalPackFile(pack.localFilePath)
            Result.success(deletedUnreferenced)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
