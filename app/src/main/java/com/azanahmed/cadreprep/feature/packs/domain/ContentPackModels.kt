package com.azanahmed.cadreprep.feature.packs.domain

import com.azanahmed.cadreprep.core.database.seed.QuestionSeedDto
import kotlinx.serialization.Serializable

@Serializable
data class PackCatalogManifestDto(
    val schemaVersion: Int = 1,
    val catalogVersion: Int = 1,
    val generatedAtEpochMs: Long = 0L,
    val packs: List<PackCatalogEntryDto> = emptyList(),
)

@Serializable
data class PackCatalogEntryDto(
    val packId: String,
    val title: String,
    val description: String = "",
    val packType: String = "QUESTIONS",
    val isFree: Boolean = true,
    val latestVersion: Int,
    val downloadUrl: String,
    val sha256: String,
    val sizeBytes: Long,
    val questionCount: Int = 0,
    val blueprintCount: Int = 0,
)

@Serializable
data class CompiledContentPackDto(
    val schemaVersion: Int = 1,
    val packId: String,
    val packVersion: Int,
    val packType: String = "QUESTIONS",
    val title: String,
    val description: String = "",
    val generatedAtEpochMs: Long = 0L,
    val questions: List<QuestionSeedDto> = emptyList(),
    val blueprints: List<CompiledMockBlueprintDto> = emptyList(),
)

@Serializable
data class CompiledMockBlueprintDto(
    val blueprintId: String,
    val examId: String? = null,
    val authorityId: String? = null,
    val title: String,
    val description: String,
    val blueprintType: String = "OFFICIAL_PATTERN",
    val verificationStatus: String = "VERIFIED_PUBLIC_PATTERN",
    val publicationStatus: String = "PUBLISHED",
    val durationSeconds: Int,
    val totalQuestions: Int,
    val defaultPositiveMarks: String,
    val defaultNegativeMarks: String,
    val unattemptedMarks: String,
    val passingPercentage: String? = null,
    val allowPauseExit: Boolean = true,
    val allowSectionJumping: Boolean = true,
    val sectionLocked: Boolean = false,
    val shuffleQuestions: Boolean = true,
    val instructionsText: String = "",
    val contentVersion: Int = 1,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val sources: List<CompiledMockSourceDto> = emptyList(),
    val sections: List<CompiledMockSectionDto> = emptyList(),
)

@Serializable
data class CompiledMockSourceDto(
    val sourceId: String,
    val sourceTitle: String,
    val issuingAuthority: String,
    val officialUrl: String,
    val documentSection: String? = null,
    val verificationDateEpochMs: Long,
    val applicableExamNote: String,
)

@Serializable
data class CompiledMockSectionDto(
    val sectionId: String,
    val orderIndex: Int,
    val title: String,
    val questionCount: Int,
    val positiveMarks: String,
    val negativeMarks: String,
    val unattemptedMarks: String,
    val sectionDurationSeconds: Int? = null,
    val filterSubjectIds: List<String> = emptyList(),
    val filterTopicId: String? = null,
    val filterDifficulty: String? = null,
    val filterExamId: String? = null,
)
