package com.azanahmed.cadreprep.feature.packs.domain

import com.azanahmed.cadreprep.core.database.entity.SubjectEntity
import com.azanahmed.cadreprep.core.database.entity.TopicEntity
import com.azanahmed.cadreprep.core.database.seed.CatalogSeedPackDto
import com.azanahmed.cadreprep.core.database.seed.QuestionSeedDto
import com.azanahmed.cadreprep.core.database.seed.QuestionSeedPackDto
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionMappingType
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.GZIPOutputStream
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

data class PackCompilationResult(
    val compiledPack: CompiledContentPackDto,
    val gzippedBytes: ByteArray,
    val sha256: String,
    val compressedSizeBytes: Long,
    val acceptedQuestionCount: Int,
    val rejectedNonProductionCount: Int,
    val rejectedInvalidCount: Int,
    val catalogEntry: PackCatalogEntryDto,
)

object ContentPackCompiler {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun compileFromSeedPack(
        catalog: CatalogSeedPackDto,
        sourcePack: QuestionSeedPackDto,
        title: String,
        description: String,
        downloadUrl: String,
        generatedAtEpochMs: Long,
        blueprints: List<CompiledMockBlueprintDto> = emptyList(),
        strictRejectInvalid: Boolean = true,
    ): PackCompilationResult {
        require(sourcePack.packTier == "PRODUCTION") {
            "Cannot compile non-production pack tier '${sourcePack.packTier}' for public release."
        }
        require(sourcePack.packId.isNotBlank()) { "packId cannot be blank" }
        require(downloadUrl.startsWith("https://")) { "downloadUrl must use HTTPS" }

        val subjectsById = catalog.subjects.associate {
            it.subjectId to SubjectEntity(
                subjectId = it.subjectId,
                name = it.name,
                description = it.description,
                displayOrder = it.displayOrder,
                supportsTemporalExpiry = it.supportsTemporalExpiry,
                active = it.active,
            )
        }
        val topicsById = catalog.topics.associate {
            it.topicId to TopicEntity(
                topicId = it.topicId,
                subjectId = it.subjectId,
                name = it.name,
                description = it.description,
                displayOrder = it.displayOrder,
                active = it.active,
            )
        }
        val examIds = catalog.exams.map { it.id }.toSet()

        val seenIds = HashSet<String>()
        val seenStemHashes = HashSet<String>()
        val accepted = mutableListOf<QuestionSeedDto>()
        var rejectedNonProd = 0
        var rejectedInvalid = 0

        for (q in sourcePack.questions) {
            if (q.verificationStatus != VerificationStatus.VERIFIED.name ||
                q.publicationStatus != PublicationStatus.PUBLISHED.name
            ) {
                rejectedNonProd += 1
                if (strictRejectInvalid) {
                    throw IllegalArgumentException(
                        "Question ${q.questionId} is ${q.verificationStatus}/${q.publicationStatus}; only VERIFIED/PUBLISHED items may enter compiled packs.",
                    )
                }
                continue
            }
            val validationError = validateQuestion(
                q = q,
                subjectsById = subjectsById,
                topicsById = topicsById,
                examIds = examIds,
                seenQuestionIds = seenIds,
                seenStemHashes = seenStemHashes,
            )
            if (validationError != null) {
                rejectedInvalid += 1
                if (strictRejectInvalid) {
                    throw IllegalArgumentException(validationError)
                }
                continue
            }
            accepted += q
        }

        val packType = when {
            accepted.isNotEmpty() && blueprints.isNotEmpty() -> "COMBINED"
            blueprints.isNotEmpty() -> "MOCK_BLUEPRINTS"
            else -> "QUESTIONS"
        }

        val compiled = CompiledContentPackDto(
            schemaVersion = 1,
            packId = sourcePack.packId,
            packVersion = sourcePack.seedVersion,
            packType = packType,
            title = title,
            description = description,
            generatedAtEpochMs = generatedAtEpochMs,
            questions = accepted,
            blueprints = blueprints,
        )

        validateCompiledPack(compiled, subjectsById, topicsById, examIds)

        val rawJson = json.encodeToString(compiled)
        val gzipped = gzip(rawJson.toByteArray(Charsets.UTF_8))
        val digest = sha256Bytes(gzipped)
        val sizeBytes = gzipped.size.toLong()

        val entry = PackCatalogEntryDto(
            packId = compiled.packId,
            title = compiled.title,
            description = compiled.description,
            packType = compiled.packType,
            isFree = true,
            latestVersion = compiled.packVersion,
            downloadUrl = downloadUrl,
            sha256 = digest,
            sizeBytes = sizeBytes,
            questionCount = compiled.questions.size,
            blueprintCount = compiled.blueprints.size,
        )

        return PackCompilationResult(
            compiledPack = compiled,
            gzippedBytes = gzipped,
            sha256 = digest,
            compressedSizeBytes = sizeBytes,
            acceptedQuestionCount = accepted.size,
            rejectedNonProductionCount = rejectedNonProd,
            rejectedInvalidCount = rejectedInvalid,
            catalogEntry = entry,
        )
    }

    fun validateCompiledPack(
        pack: CompiledContentPackDto,
        subjectsById: Map<String, SubjectEntity>,
        topicsById: Map<String, TopicEntity>,
        examIds: Set<String>,
    ) {
        require(pack.schemaVersion == 1) { "Unsupported compiled pack schemaVersion: ${pack.schemaVersion}" }
        require(pack.packId.isNotBlank()) { "packId cannot be blank" }
        require(pack.packVersion >= 1) { "packVersion must be >= 1" }
        require(pack.questions.isNotEmpty() || pack.blueprints.isNotEmpty()) {
            "Compiled pack ${pack.packId} contains no questions or blueprints."
        }

        val seenQuestionIds = HashSet<String>(pack.questions.size)
        val seenStemHashes = HashSet<String>(pack.questions.size)

        pack.questions.forEach { q ->
            val err = validateQuestion(
                q = q,
                subjectsById = subjectsById,
                topicsById = topicsById,
                examIds = examIds,
                seenQuestionIds = seenQuestionIds,
                seenStemHashes = seenStemHashes,
            )
            if (err != null) throw IllegalArgumentException(err)
        }

        val seenBlueprintIds = HashSet<String>(pack.blueprints.size)
        pack.blueprints.forEach { bp ->
            require(bp.blueprintId.isNotBlank()) { "Blueprint ID cannot be blank" }
            require(seenBlueprintIds.add(bp.blueprintId)) { "Duplicate blueprintId ${bp.blueprintId}" }
            require(bp.title.isNotBlank()) { "Blueprint title cannot be blank" }
            require(bp.durationSeconds > 0 && bp.totalQuestions > 0) {
                "Invalid duration or question count for blueprint ${bp.blueprintId}"
            }
            require(bp.sections.isNotEmpty()) { "Blueprint ${bp.blueprintId} must define at least one section" }
            val type = MockBlueprintType.valueOf(bp.blueprintType)
            val verification = MockBlueprintVerificationStatus.valueOf(bp.verificationStatus)
            val publication = MockBlueprintPublicationStatus.valueOf(bp.publicationStatus)
            require(publication == MockBlueprintPublicationStatus.PUBLISHED) {
                "Compiled blueprint ${bp.blueprintId} must be PUBLISHED"
            }
            if (type == MockBlueprintType.OFFICIAL_VERIFIED) {
                require(verification == MockBlueprintVerificationStatus.VERIFIED) {
                    "Official pattern blueprint ${bp.blueprintId} must be VERIFIED"
                }
                require(bp.sources.isNotEmpty()) {
                    "Official pattern blueprint ${bp.blueprintId} requires verified public sources"
                }
            }
            bp.sources.forEach { src ->
                require(src.officialUrl.startsWith("https://")) {
                    "Blueprint source must use HTTPS: ${src.officialUrl}"
                }
            }
        }
    }

    private fun validateQuestion(
        q: QuestionSeedDto,
        subjectsById: Map<String, SubjectEntity>,
        topicsById: Map<String, TopicEntity>,
        examIds: Set<String>,
        seenQuestionIds: MutableSet<String>,
        seenStemHashes: MutableSet<String>,
    ): String? {
        if (q.questionId.isBlank()) return "questionId cannot be blank"
        if (!seenQuestionIds.add(q.questionId)) return "Duplicate questionId: ${q.questionId}"
        if (q.verificationStatus != VerificationStatus.VERIFIED.name) {
            return "Question ${q.questionId} is not VERIFIED"
        }
        if (q.publicationStatus != PublicationStatus.PUBLISHED.name) {
            return "Question ${q.questionId} is not PUBLISHED"
        }
        if (q.statement.isBlank() || q.explanation.isBlank() || q.distractorExplanation.isBlank()) {
            return "Question ${q.questionId} has blank text fields"
        }
        if (q.sourceReference.isBlank() || q.sourceTitle.isBlank()) {
            return "Question ${q.questionId} missing source reference or title"
        }
        if (q.contentVersion < 1) return "Question ${q.questionId} has invalid contentVersion"

        val stemHash = SeedImporter.normalizedStemSha256(q.statement)
        if (!seenStemHashes.add(stemHash)) {
            return "Duplicate normalized question stem detected at ${q.questionId}"
        }

        if (q.options.size != 4) return "Question ${q.questionId} must have 4 options"
        val optionIds = q.options.map { it.optionId }.toSet()
        if (optionIds.size != 4 || q.correctOptionId !in optionIds) {
            return "Invalid option IDs or correctOptionId in ${q.questionId}"
        }
        if (q.options.any { it.text.isBlank() || it.label.isBlank() }) {
            return "Blank option text or label in ${q.questionId}"
        }
        if (q.options.map { it.orderIndex }.toSet() != setOf(0, 1, 2, 3)) {
            return "Options orderIndex must be 0..3 in ${q.questionId}"
        }

        val subject = subjectsById[q.subjectId]
            ?: return "Unknown subjectId ${q.subjectId} in ${q.questionId}"
        val topic = topicsById[q.topicId]
            ?: return "Unknown topicId ${q.topicId} in ${q.questionId}"
        if (topic.subjectId != subject.subjectId) {
            return "Topic ${q.topicId} does not belong to ${q.subjectId}"
        }

        if (subject.supportsTemporalExpiry &&
            (q.effectiveDateEpochMs == null || q.publishedAtEpochMs == null || q.reviewDueAtEpochMs == null)
        ) {
            return "Temporal Current Affairs question ${q.questionId} missing required dates"
        }

        q.associatedExamMappings.forEach { mapping ->
            if (mapping.examId !in examIds) return "Unknown examId ${mapping.examId} in ${q.questionId}"
            if (mapping.sourceReference.isBlank()) return "Blank exam mapping source in ${q.questionId}"
            runCatching { QuestionMappingType.valueOf(mapping.mappingType) }
                .onFailure { return "Invalid mappingType ${mapping.mappingType}" }
        }

        runCatching { Difficulty.valueOf(q.difficulty) }
            .onFailure { return "Invalid difficulty ${q.difficulty}" }

        return null
    }

    fun gzip(data: ByteArray): ByteArray {
        val baos = ByteArrayOutputStream()
        GZIPOutputStream(baos).use { it.write(data) }
        return baos.toByteArray()
    }

    fun sha256Bytes(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString("") { "%02x".format(it) }
    }
}
