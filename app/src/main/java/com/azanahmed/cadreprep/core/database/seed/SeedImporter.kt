package com.azanahmed.cadreprep.core.database.seed

import android.content.Context
import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.entity.AuthoritySourceEntity
import com.azanahmed.cadreprep.core.database.entity.ExamEntity
import com.azanahmed.cadreprep.core.database.entity.ExamFocusAreaEntity
import com.azanahmed.cadreprep.core.database.entity.ExaminationAuthorityEntity
import com.azanahmed.cadreprep.core.database.entity.InstalledContentMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionExamLinkEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.entity.SeedMetadataEntity
import com.azanahmed.cadreprep.core.database.entity.SubjectEntity
import com.azanahmed.cadreprep.core.database.entity.TopicEntity
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.PatternVerificationStatus
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionMappingType
import com.azanahmed.cadreprep.core.model.VerificationStatus
import java.io.FileNotFoundException
import java.security.MessageDigest
import java.util.Locale
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class SeedImportResult(
    val catalogImportedCount: Int,
    val questionImportedCount: Int,
    val skippedDuplicateStemCount: Int = 0,
    val debugSamplePackLoaded: Boolean,
)

class SeedImporter(
    private val context: Context,
    private val database: CadrePrepDatabase,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val isDebugContentAllowed: Boolean,
    private val json: Json = Json { ignoreUnknownKeys = true },
) {
    private val mutex = Mutex()

    @Volatile
    private var initialSeedCompleted: Boolean = false

    suspend fun ensureSeeded(): SeedImportResult {
        if (initialSeedCompleted) {
            return SeedImportResult(
                catalogImportedCount = 0,
                questionImportedCount = 0,
                debugSamplePackLoaded = false,
            )
        }
        return mutex.withLock {
            if (initialSeedCompleted) {
                return@withLock SeedImportResult(
                    catalogImportedCount = 0,
                    questionImportedCount = 0,
                    debugSamplePackLoaded = false,
                )
            }
            withContext(dispatchers.io) {
                val catalogJson = readAssetText(CATALOG_SEED_ASSET)
                val catalogCount = importCatalogFromJsonInternal(catalogJson, CATALOG_SEED_ASSET)

                var questionCount = 0
                var skippedDuplicates = 0
                var debugPackLoaded = false
                if (isDebugContentAllowed) {
                    val devQuestionsJson = readOptionalAssetText(DEV_QUESTIONS_ASSET)
                    if (devQuestionsJson != null) {
                        val outcome = importQuestionPackFromJsonInternal(
                            rawJson = devQuestionsJson,
                            assetName = DEV_QUESTIONS_ASSET,
                        )
                        questionCount = outcome.importedCount
                        skippedDuplicates = outcome.skippedDuplicateCount
                        debugPackLoaded = outcome.importedCount > 0 ||
                            database.seedMetadataDao().getSeedMetadata(DEV_QUESTIONS_PACK_ID) != null
                    }
                }
                initialSeedCompleted = true
                SeedImportResult(
                    catalogImportedCount = catalogCount,
                    questionImportedCount = questionCount,
                    skippedDuplicateStemCount = skippedDuplicates,
                    debugSamplePackLoaded = debugPackLoaded,
                )
            }
        }
    }

    suspend fun importCatalogFromJson(
        rawJson: String,
        assetName: String = CATALOG_SEED_ASSET,
    ): Int = mutex.withLock {
        withContext(dispatchers.io) {
            importCatalogFromJsonInternal(rawJson, assetName)
        }
    }

    suspend fun importQuestionPackFromJson(
        rawJson: String,
        assetName: String = DEV_QUESTIONS_ASSET,
    ): Int = mutex.withLock {
        withContext(dispatchers.io) {
            importQuestionPackFromJsonInternal(rawJson, assetName).importedCount
        }
    }

    private suspend fun importCatalogFromJsonInternal(
        rawJson: String,
        assetName: String,
    ): Int {
        val checksum = sha256(rawJson)
        val pack = json.decodeFromString<CatalogSeedPackDto>(rawJson)
        validateCatalogPack(pack)

        val existingMetadata = database.seedMetadataDao().getSeedMetadata(pack.packId)
        if (existingMetadata != null &&
            existingMetadata.seedVersion == pack.seedVersion &&
            existingMetadata.checksumSha256 == checksum
        ) {
            return 0
        }

        val authorities = pack.authorities.map { dto ->
            ExaminationAuthorityEntity(
                id = dto.id,
                shortName = dto.shortName,
                fullName = dto.fullName,
                category = ExamCategory.valueOf(dto.category),
                classificationLabel = dto.classificationLabel,
                isOfficialCommission = dto.isOfficialCommission,
                summary = dto.summary,
                verificationNotice = dto.verificationNotice,
                displayOrder = dto.displayOrder,
            )
        }

        val sources = pack.authorities.flatMap { dto ->
            dto.officialSources.mapIndexed { index, source ->
                AuthoritySourceEntity(
                    authorityId = dto.id,
                    orderIndex = index,
                    label = source.label,
                    url = source.url,
                    description = source.description,
                )
            }
        }

        val exams = pack.exams.map { dto ->
            ExamEntity(
                id = dto.id,
                authorityId = dto.authorityId,
                title = dto.title,
                categoryTag = dto.categoryTag,
                targetCandidates = dto.targetCandidates,
                description = dto.description,
                patternVerificationStatus = PatternVerificationStatus.valueOf(dto.patternVerificationStatus),
                officialSourceUrl = dto.officialSourceUrl,
                displayOrder = dto.displayOrder,
            )
        }

        val focusAreas = pack.exams.flatMap { dto ->
            dto.preparationFocusAreas.mapIndexed { index, area ->
                ExamFocusAreaEntity(
                    examId = dto.id,
                    orderIndex = index,
                    focusArea = area,
                )
            }
        }

        val subjects = pack.subjects.map { dto ->
            SubjectEntity(
                subjectId = dto.subjectId,
                name = dto.name,
                description = dto.description,
                displayOrder = dto.displayOrder,
                supportsTemporalExpiry = dto.supportsTemporalExpiry,
                active = dto.active,
            )
        }

        val topics = pack.topics.map { dto ->
            TopicEntity(
                topicId = dto.topicId,
                subjectId = dto.subjectId,
                name = dto.name,
                description = dto.description,
                displayOrder = dto.displayOrder,
                active = dto.active,
            )
        }

        val now = clock.nowEpochMs()
        val totalItems = authorities.size + exams.size + subjects.size + topics.size

        database.withTransaction {
            database.catalogDao().upsertCatalogSeed(
                authorities = authorities,
                sources = sources,
                exams = exams,
                focusAreas = focusAreas,
                subjects = subjects,
                topics = topics,
            )
            database.seedMetadataDao().upsertSeedMetadata(
                SeedMetadataEntity(
                    packId = pack.packId,
                    seedVersion = pack.seedVersion,
                    packType = PACK_TYPE_CATALOG,
                    importedAtEpochMs = now,
                    recordCountsSummary = "authorities=${authorities.size},exams=${exams.size},subjects=${subjects.size},topics=${topics.size}",
                    checksumSha256 = checksum,
                ),
            )
            database.seedMetadataDao().upsertInstalledContentMetadata(
                InstalledContentMetadataEntity(
                    contentKey = CONTENT_KEY_CATALOG,
                    version = pack.seedVersion,
                    sourceAsset = assetName,
                    updatedAtEpochMs = now,
                    itemCount = totalItems,
                ),
            )
        }
        return totalItems
    }

    private data class QuestionPackImportOutcome(
        val importedCount: Int,
        val skippedDuplicateCount: Int,
    )

    private suspend fun importQuestionPackFromJsonInternal(
        rawJson: String,
        assetName: String,
    ): QuestionPackImportOutcome {
        val checksum = sha256(rawJson)
        val pack = json.decodeFromString<QuestionSeedPackDto>(rawJson)

        if (!isDebugContentAllowed && pack.packTier != PACK_TIER_PRODUCTION) {
            return QuestionPackImportOutcome(importedCount = 0, skippedDuplicateCount = 0)
        }

        val existingMetadata = database.seedMetadataDao().getSeedMetadata(pack.packId)
        if (existingMetadata != null &&
            existingMetadata.seedVersion == pack.seedVersion &&
            existingMetadata.checksumSha256 == checksum
        ) {
            return QuestionPackImportOutcome(importedCount = 0, skippedDuplicateCount = 0)
        }

        val subjectsById = database.catalogDao().getActiveSubjects().associateBy { it.subjectId }
        val topicsById = database.catalogDao().getAllActiveTopics().associateBy { it.topicId }
        val examIds = database.catalogDao().getExamsWithFocusAreas().map { it.exam.id }.toSet()

        validateQuestionPack(
            pack = pack,
            subjectsById = subjectsById,
            topicsById = topicsById,
            examIds = examIds,
            requireProductionApproved = !isDebugContentAllowed,
        )

        val questionEntities = mutableListOf<QuestionEntity>()
        val optionEntities = mutableListOf<QuestionOptionEntity>()
        val examLinks = mutableListOf<QuestionExamLinkEntity>()
        var skippedDuplicates = 0

        for (dto in pack.questions) {
            val stemHash = normalizedStemSha256(dto.statement)
            val existingOwner = database.questionDao().findQuestionIdByStemHash(stemHash)
            if (existingOwner != null && existingOwner != dto.questionId) {
                skippedDuplicates++
                continue
            }

            val verification = VerificationStatus.valueOf(dto.verificationStatus)
            val publication = PublicationStatus.valueOf(dto.publicationStatus)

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
                verificationStatus = verification,
                publicationStatus = publication,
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

        val now = clock.nowEpochMs()
        val activeIds = questionEntities.map { it.questionId }

        database.withTransaction {
            questionEntities.chunked(BATCH_SIZE).forEach { batch ->
                val batchIds = batch.map { it.questionId }.toSet()
                database.questionDao().upsertQuestionPackBatch(
                    questions = batch,
                    options = optionEntities.filter { it.questionId in batchIds },
                    examLinks = examLinks.filter { it.questionId in batchIds },
                )
            }
            if (activeIds.isNotEmpty()) {
                database.questionDao().retireMissingPackQuestions(pack.packId, activeIds)
            }
            database.seedMetadataDao().upsertSeedMetadata(
                SeedMetadataEntity(
                    packId = pack.packId,
                    seedVersion = pack.seedVersion,
                    packType = pack.packTier,
                    importedAtEpochMs = now,
                    recordCountsSummary = "questions=${questionEntities.size},skipped_duplicates=$skippedDuplicates",
                    checksumSha256 = checksum,
                ),
            )
            database.seedMetadataDao().upsertInstalledContentMetadata(
                InstalledContentMetadataEntity(
                    contentKey = "question_pack_${pack.packId}",
                    version = pack.seedVersion,
                    sourceAsset = assetName,
                    updatedAtEpochMs = now,
                    itemCount = questionEntities.size,
                ),
            )
        }

        return QuestionPackImportOutcome(
            importedCount = questionEntities.size,
            skippedDuplicateCount = skippedDuplicates,
        )
    }

    private fun validateCatalogPack(pack: CatalogSeedPackDto) {
        require(pack.packId.isNotBlank()) { "Catalog packId cannot be blank" }
        require(pack.seedVersion >= 1) { "Catalog seedVersion must be >= 1" }
        require(pack.authorities.isNotEmpty()) { "Catalog authorities cannot be empty" }
        require(pack.subjects.isNotEmpty()) { "Catalog subjects cannot be empty" }
        require(pack.topics.isNotEmpty()) { "Catalog topics cannot be empty" }

        val authorityIds = pack.authorities.map { it.id }.toSet()
        require(authorityIds.size == pack.authorities.size) { "Duplicate authority id in catalog" }
        pack.authorities.forEach { auth ->
            require(auth.officialSources.isNotEmpty()) { "Authority ${auth.id} must have official sources" }
            auth.officialSources.forEach { source ->
                require(source.url.startsWith("https://")) { "Official source must use HTTPS: ${source.url}" }
            }
            ExamCategory.valueOf(auth.category)
        }

        val examIds = pack.exams.map { it.id }.toSet()
        require(examIds.size == pack.exams.size) { "Duplicate exam id in catalog" }
        pack.exams.forEach { exam ->
            require(exam.authorityId in authorityIds) { "Exam ${exam.id} references missing authority ${exam.authorityId}" }
            PatternVerificationStatus.valueOf(exam.patternVerificationStatus)
        }

        val subjectIds = pack.subjects.map { it.subjectId }.toSet()
        require(subjectIds.size == pack.subjects.size) { "Duplicate subjectId in catalog" }

        val topicIds = pack.topics.map { it.topicId }.toSet()
        require(topicIds.size == pack.topics.size) { "Duplicate topicId in catalog" }
        pack.topics.forEach { topic ->
            require(topic.subjectId in subjectIds) { "Topic ${topic.topicId} references missing subject ${topic.subjectId}" }
        }
    }

    private fun validateQuestionPack(
        pack: QuestionSeedPackDto,
        subjectsById: Map<String, SubjectEntity>,
        topicsById: Map<String, TopicEntity>,
        examIds: Set<String>,
        requireProductionApproved: Boolean,
    ) {
        require(pack.packId.isNotBlank()) { "Question packId cannot be blank" }
        require(pack.seedVersion >= 1) { "Question seedVersion must be >= 1" }
        require(pack.questions.isNotEmpty()) { "Question pack ${pack.packId} cannot be empty" }

        val seenQuestionIds = HashSet<String>(pack.questions.size)
        val seenStemHashes = HashSet<String>(pack.questions.size)

        pack.questions.forEach { q ->
            require(q.questionId.isNotBlank()) { "questionId cannot be blank" }
            require(seenQuestionIds.add(q.questionId)) { "Duplicate questionId in pack: ${q.questionId}" }
            require(q.statement.isNotBlank()) { "Statement blank for ${q.questionId}" }
            require(q.explanation.isNotBlank()) { "Explanation blank for ${q.questionId}" }
            require(q.distractorExplanation.isNotBlank()) { "Distractor explanation blank for ${q.questionId}" }
            require(q.sourceReference.isNotBlank()) { "sourceReference blank for ${q.questionId}" }
            require(q.sourceTitle.isNotBlank()) { "sourceTitle blank for ${q.questionId}" }
            require(q.contentVersion >= 1) { "Invalid contentVersion for ${q.questionId}" }

            val stemHash = normalizedStemSha256(q.statement)
            require(seenStemHashes.add(stemHash)) {
                "Duplicate normalized question stem in pack at ${q.questionId}"
            }

            require(q.options.size == 4) { "Question ${q.questionId} must have exactly 4 options" }
            val optionIds = q.options.map { it.optionId }.toSet()
            require(optionIds.size == 4) { "Duplicate optionId in ${q.questionId}" }
            require(q.correctOptionId in optionIds) {
                "correctOptionId ${q.correctOptionId} missing from options in ${q.questionId}"
            }
            require(q.options.all { it.text.isNotBlank() && it.label.isNotBlank() }) {
                "Blank option text/label in ${q.questionId}"
            }
            val orderIndices = q.options.map { it.orderIndex }.toSet()
            require(orderIndices == setOf(0, 1, 2, 3)) {
                "Options orderIndex must be 0..3 in ${q.questionId}"
            }

            val subject = requireNotNull(subjectsById[q.subjectId]) {
                "Unknown subjectId ${q.subjectId} in ${q.questionId}"
            }
            val topic = requireNotNull(topicsById[q.topicId]) {
                "Unknown topicId ${q.topicId} in ${q.questionId}"
            }
            require(topic.subjectId == subject.subjectId) {
                "Topic ${q.topicId} does not belong to subject ${q.subjectId} in ${q.questionId}"
            }

            if (subject.supportsTemporalExpiry) {
                require(
                    q.effectiveDateEpochMs != null &&
                        q.publishedAtEpochMs != null &&
                        q.reviewDueAtEpochMs != null,
                ) {
                    "Current Affairs question ${q.questionId} requires effectiveDateEpochMs, publishedAtEpochMs, and reviewDueAtEpochMs"
                }
            }

            q.associatedExamMappings.forEach { mapping ->
                require(mapping.examId in examIds) {
                    "Unknown examId ${mapping.examId} in ${q.questionId}"
                }
                require(mapping.sourceReference.isNotBlank()) {
                    "Exam mapping sourceReference blank in ${q.questionId}"
                }
                QuestionMappingType.valueOf(mapping.mappingType)
            }

            Difficulty.valueOf(q.difficulty)
            val verification = VerificationStatus.valueOf(q.verificationStatus)
            val publication = PublicationStatus.valueOf(q.publicationStatus)
            if (requireProductionApproved) {
                require(
                    verification == VerificationStatus.VERIFIED &&
                        publication == PublicationStatus.PUBLISHED,
                ) {
                    "Non-production question ${q.questionId} is blocked when debug content is disallowed"
                }
            }
        }
    }

    private fun readAssetText(assetPath: String): String =
        context.assets.open(assetPath).bufferedReader(Charsets.UTF_8).use { it.readText() }

    private fun readOptionalAssetText(assetPath: String): String? =
        try {
            readAssetText(assetPath)
        } catch (_: FileNotFoundException) {
            null
        }

    companion object {
        const val CATALOG_SEED_ASSET = "seed/catalog_seed_v1.json"
        const val DEV_QUESTIONS_ASSET = "seed/dev_questions_pack_v1.json"
        const val DEV_QUESTIONS_PACK_ID = "dev_questions_pack"
        private const val PACK_TYPE_CATALOG = "CATALOG"
        private const val PACK_TIER_PRODUCTION = "PRODUCTION"
        private const val CONTENT_KEY_CATALOG = "catalog_core"
        private const val BATCH_SIZE = 100

        fun normalizedStemSha256(statement: String): String {
            val normalized = statement
                .trim()
                .lowercase(Locale.ROOT)
                .replace(Regex("\\s+"), " ")
            return sha256(normalized)
        }

        fun sha256(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString(separator = "") { "%02x".format(it) }
        }
    }
}
