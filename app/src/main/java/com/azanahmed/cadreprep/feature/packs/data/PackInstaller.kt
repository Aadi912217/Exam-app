package com.azanahmed.cadreprep.feature.packs.data

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.dao.ContentPackDao
import com.azanahmed.cadreprep.core.database.dao.MockExamDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.dao.SeedMetadataDao
import com.azanahmed.cadreprep.core.database.entity.ContentPackEntity
import com.azanahmed.cadreprep.core.database.entity.InstalledContentMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintSourceEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionExamLinkEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionSnapshotEntity
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.ContentPackType
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionMappingType
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import com.azanahmed.cadreprep.feature.packs.domain.CompiledContentPackDto
import com.azanahmed.cadreprep.feature.packs.domain.ContentPackCompiler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SnapshotOptionDto(
    val optionId: String,
    val label: String,
    val text: String,
    val orderIndex: Int,
)

data class PackInstallResult(
    val packId: String,
    val installedVersion: Int,
    val importedQuestionCount: Int,
    val skippedDuplicateStemsCount: Int,
    val importedBlueprintCount: Int,
)

class PackInstaller(
    private val database: CadrePrepDatabase,
    private val catalogDao: CatalogDao,
    private val questionDao: QuestionDao,
    private val mockExamDao: MockExamDao,
    private val contentPackDao: ContentPackDao,
    private val seedMetadataDao: SeedMetadataDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val syncOutboxWriter: SyncOutboxWriter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    suspend fun installFromJson(
        packJson: String,
        sourceUrl: String,
        localFilePath: String?,
        sha256: String,
        sizeBytes: Long,
    ): Result<PackInstallResult> = withContext(dispatchers.io) {
        try {
            val pack = json.decodeFromString<CompiledContentPackDto>(packJson)
            val subjectsById = catalogDao.getActiveSubjects().associateBy { it.subjectId }
            val topicsById = catalogDao.getAllActiveTopics().associateBy { it.topicId }
            val examIds = catalogDao.getExamsWithFocusAreas().map { it.exam.id }.toSet()

            ContentPackCompiler.validateCompiledPack(
                pack = pack,
                subjectsById = subjectsById,
                topicsById = topicsById,
                examIds = examIds,
            )

            val now = clock.nowEpochMs()
            val ownerId = activeOwnerProvider.ensureInitialized()
            val existingByQuestionId = questionDao.getQuestionsByPackId(pack.packId).associateBy { it.questionId }

            val questionEntities = mutableListOf<QuestionEntity>()
            val optionEntities = mutableListOf<QuestionOptionEntity>()
            val examLinks = mutableListOf<QuestionExamLinkEntity>()
            val snapshotsToInsert = mutableListOf<QuestionSnapshotEntity>()
            var skippedDuplicates = 0

            for (dto in pack.questions) {
                val stemHash = SeedImporter.normalizedStemSha256(dto.statement)
                val stemOwner = questionDao.findQuestionIdByStemHash(stemHash)
                if (stemOwner != null && stemOwner != dto.questionId) {
                    skippedDuplicates += 1
                    continue
                }

                // Preserve immutable historical snapshot before overwriting a higher version
                val existingEntity = existingByQuestionId[dto.questionId]
                if (existingEntity != null && existingEntity.contentVersion != dto.contentVersion) {
                    val existingFull = questionDao.getQuestionWithRelationsById(dto.questionId)
                    if (existingFull != null) {
                        val snapshotOptions = existingFull.options
                            .sortedBy { it.orderIndex }
                            .map {
                                SnapshotOptionDto(
                                    optionId = it.optionId,
                                    label = it.label,
                                    text = it.text,
                                    orderIndex = it.orderIndex,
                                )
                            }
                        snapshotsToInsert += QuestionSnapshotEntity(
                            questionId = existingEntity.questionId,
                            contentVersion = existingEntity.contentVersion,
                            packId = existingEntity.packId,
                            statement = existingEntity.statement,
                            optionsJson = json.encodeToString(snapshotOptions),
                            correctOptionId = existingEntity.correctOptionId,
                            explanation = existingEntity.explanation,
                            distractorExplanation = existingEntity.distractorExplanation,
                            subjectId = existingEntity.subjectId,
                            topicId = existingEntity.topicId,
                            difficulty = existingEntity.difficulty.name,
                            sourceReference = existingEntity.sourceReference,
                            sourceTitle = existingEntity.sourceTitle,
                            sourceLocation = existingEntity.sourceLocation,
                            verificationStatus = existingEntity.verificationStatus.name,
                            publicationStatus = existingEntity.publicationStatus.name,
                            capturedAtEpochMs = now,
                        )
                    }
                }

                questionEntities += QuestionEntity(
                    questionId = dto.questionId,
                    statement = dto.statement.trim(),
                    correctOptionId = dto.correctOptionId,
                    explanation = dto.explanation.trim(),
                    distractorExplanation = dto.distractorExplanation.trim(),
                    subjectId = dto.subjectId,
                    topicId = dto.topicId,
                    difficulty = Difficulty.valueOf(dto.difficulty),
                    language = dto.language,
                    sourceReference = dto.sourceReference.trim(),
                    sourceTitle = dto.sourceTitle.trim(),
                    sourceLocation = dto.sourceLocation?.trim()?.takeIf { it.isNotEmpty() },
                    verificationStatus = VerificationStatus.valueOf(dto.verificationStatus),
                    publicationStatus = PublicationStatus.valueOf(dto.publicationStatus),
                    contentVersion = dto.contentVersion,
                    createdAtEpochMs = dto.createdAtEpochMs,
                    lastVerifiedAtEpochMs = dto.lastVerifiedAtEpochMs,
                    effectiveDateEpochMs = dto.effectiveDateEpochMs,
                    publishedAtEpochMs = dto.publishedAtEpochMs,
                    reviewDueAtEpochMs = dto.reviewDueAtEpochMs,
                    packId = pack.packId,
                    normalizedStemHash = stemHash,
                )

                dto.options.sortedBy { it.orderIndex }.forEach { opt ->
                    optionEntities += QuestionOptionEntity(
                        questionId = dto.questionId,
                        optionId = opt.optionId,
                        label = opt.label,
                        text = opt.text.trim(),
                        orderIndex = opt.orderIndex,
                    )
                }

                dto.associatedExamMappings.forEach { mapping ->
                    examLinks += QuestionExamLinkEntity(
                        questionId = dto.questionId,
                        examId = mapping.examId,
                        mappingType = QuestionMappingType.valueOf(mapping.mappingType),
                        sourceReference = mapping.sourceReference.trim(),
                    )
                }
            }

            val packType = enumValues<ContentPackType>().firstOrNull { it.name == pack.packType }
                ?: ContentPackType.QUESTIONS

            database.withTransaction {
                if (snapshotsToInsert.isNotEmpty()) {
                    contentPackDao.insertQuestionSnapshots(snapshotsToInsert)
                }

                questionEntities.chunked(BATCH_SIZE).forEach { batch ->
                    val batchIds = batch.map { it.questionId }.toSet()
                    questionDao.upsertQuestionPackBatch(
                        questions = batch,
                        options = optionEntities.filter { it.questionId in batchIds },
                        examLinks = examLinks.filter { it.questionId in batchIds },
                    )
                }

                val activeIds = questionEntities.map { it.questionId }
                if (activeIds.isNotEmpty()) {
                    questionDao.retireMissingPackQuestions(pack.packId, activeIds)
                }

                pack.blueprints.forEach { bp ->
                    val entity = MockBlueprintEntity(
                        blueprintId = bp.blueprintId,
                        examId = bp.examId,
                        authorityId = bp.authorityId,
                        title = bp.title,
                        description = bp.description,
                        blueprintType = MockBlueprintType.valueOf(bp.blueprintType),
                        verificationStatus = MockBlueprintVerificationStatus.valueOf(bp.verificationStatus),
                        publicationStatus = MockBlueprintPublicationStatus.valueOf(bp.publicationStatus),
                        durationSeconds = bp.durationSeconds,
                        totalQuestions = bp.totalQuestions,
                        defaultPositiveMarks = bp.defaultPositiveMarks,
                        defaultNegativeMarks = bp.defaultNegativeMarks,
                        unattemptedMarks = bp.unattemptedMarks,
                        passingPercentage = bp.passingPercentage,
                        allowPauseExit = bp.allowPauseExit,
                        allowSectionJumping = bp.allowSectionJumping,
                        sectionLocked = bp.sectionLocked,
                        shuffleQuestions = bp.shuffleQuestions,
                        instructionsText = bp.instructionsText,
                        contentVersion = bp.contentVersion,
                        createdAtEpochMs = bp.createdAtEpochMs,
                        updatedAtEpochMs = bp.updatedAtEpochMs,
                    )
                    val sources = bp.sources.map { s ->
                        MockBlueprintSourceEntity(
                            sourceId = s.sourceId,
                            blueprintId = bp.blueprintId,
                            sourceTitle = s.sourceTitle,
                            issuingAuthority = s.issuingAuthority,
                            officialUrl = s.officialUrl,
                            documentSection = s.documentSection,
                            verificationDateEpochMs = s.verificationDateEpochMs,
                            applicableExamNote = s.applicableExamNote,
                        )
                    }
                    val sections = bp.sections.map { sec ->
                        MockSectionEntity(
                            sectionId = sec.sectionId,
                            blueprintId = bp.blueprintId,
                            orderIndex = sec.orderIndex,
                            title = sec.title,
                            questionCount = sec.questionCount,
                            positiveMarks = sec.positiveMarks,
                            negativeMarks = sec.negativeMarks,
                            unattemptedMarks = sec.unattemptedMarks,
                            sectionDurationSeconds = sec.sectionDurationSeconds,
                            filterSubjectIdsCsv = sec.filterSubjectIds.joinToString(","),
                            filterTopicId = sec.filterTopicId,
                            filterDifficulty = sec.filterDifficulty,
                            filterExamId = sec.filterExamId,
                        )
                    }
                    mockExamDao.saveFullBlueprint(entity, sources, sections)
                }

                val existingPackRow = contentPackDao.getPack(pack.packId)
                contentPackDao.upsertPack(
                    ContentPackEntity(
                        packId = pack.packId,
                        title = existingPackRow?.title ?: pack.title,
                        description = existingPackRow?.description ?: pack.description,
                        packType = packType,
                        isFree = true,
                        remoteLatestVersion = maxOf(existingPackRow?.remoteLatestVersion ?: pack.packVersion, pack.packVersion),
                        installedVersion = pack.packVersion,
                        downloadUrl = existingPackRow?.downloadUrl ?: sourceUrl,
                        sha256 = sha256,
                        sizeBytes = sizeBytes,
                        questionCount = questionEntities.size,
                        blueprintCount = pack.blueprints.size,
                        installState = ContentPackInstallState.INSTALLED,
                        progressPercent = 100,
                        localFilePath = localFilePath,
                        lastError = null,
                        installedAtEpochMs = now,
                        updatedAtEpochMs = now,
                    ),
                )

                seedMetadataDao.upsertInstalledContentMetadata(
                    InstalledContentMetadataEntity(
                        contentKey = "content_pack_${pack.packId}",
                        version = pack.packVersion,
                        sourceAsset = sourceUrl,
                        updatedAtEpochMs = now,
                        itemCount = questionEntities.size + pack.blueprints.size,
                        packType = packType.name,
                        sha256 = sha256,
                        sizeBytes = sizeBytes,
                        installState = ContentPackInstallState.INSTALLED.name,
                    ),
                )

                if (!OwnerScope.isGuest(ownerId)) {
                    syncOutboxWriter.enqueuePackState(
                        ownerId = ownerId,
                        packId = pack.packId,
                        installedVersion = pack.packVersion,
                        installState = ContentPackInstallState.INSTALLED.name,
                    )
                }
            }

            Result.success(
                PackInstallResult(
                    packId = pack.packId,
                    installedVersion = pack.packVersion,
                    importedQuestionCount = questionEntities.size,
                    skippedDuplicateStemsCount = skippedDuplicates,
                    importedBlueprintCount = pack.blueprints.size,
                ),
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val BATCH_SIZE = 100
    }
}
