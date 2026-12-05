package com.azanahmed.cadreprep.core.database.seed

import kotlinx.serialization.Serializable

@Serializable
data class CatalogSeedPackDto(
    val packId: String,
    val seedVersion: Int,
    val authorities: List<AuthoritySeedDto>,
    val exams: List<ExamSeedDto>,
    val subjects: List<SubjectSeedDto>,
    val topics: List<TopicSeedDto>,
)

@Serializable
data class AuthoritySeedDto(
    val id: String,
    val shortName: String,
    val fullName: String,
    val category: String,
    val classificationLabel: String,
    val isOfficialCommission: Boolean,
    val summary: String,
    val verificationNotice: String,
    val displayOrder: Int,
    val officialSources: List<AuthoritySourceSeedDto>,
)

@Serializable
data class AuthoritySourceSeedDto(
    val label: String,
    val url: String,
    val description: String,
)

@Serializable
data class ExamSeedDto(
    val id: String,
    val authorityId: String,
    val title: String,
    val categoryTag: String,
    val targetCandidates: String,
    val description: String,
    val patternVerificationStatus: String,
    val officialSourceUrl: String,
    val displayOrder: Int,
    val preparationFocusAreas: List<String>,
)

@Serializable
data class SubjectSeedDto(
    val subjectId: String,
    val name: String,
    val description: String,
    val displayOrder: Int,
    val supportsTemporalExpiry: Boolean = false,
    val active: Boolean = true,
)

@Serializable
data class TopicSeedDto(
    val topicId: String,
    val subjectId: String,
    val name: String,
    val description: String,
    val displayOrder: Int,
    val active: Boolean = true,
)

@Serializable
data class QuestionSeedPackDto(
    val packId: String,
    val seedVersion: Int,
    val packTier: String = "DEVELOPMENT_SAMPLE",
    val questions: List<QuestionSeedDto>,
)

@Serializable
data class QuestionSeedDto(
    val questionId: String,
    val statement: String,
    val options: List<QuestionOptionSeedDto>,
    val correctOptionId: String,
    val explanation: String,
    val distractorExplanation: String,
    val subjectId: String,
    val topicId: String,
    val difficulty: String,
    val language: String = "en",
    val associatedExamMappings: List<QuestionExamMappingSeedDto> = emptyList(),
    val sourceReference: String,
    val sourceTitle: String,
    val sourceLocation: String? = null,
    val verificationStatus: String,
    val publicationStatus: String,
    val contentVersion: Int,
    val createdAtEpochMs: Long,
    val lastVerifiedAtEpochMs: Long,
    val effectiveDateEpochMs: Long? = null,
    val publishedAtEpochMs: Long? = null,
    val reviewDueAtEpochMs: Long? = null,
)

@Serializable
data class QuestionOptionSeedDto(
    val optionId: String,
    val label: String,
    val text: String,
    val orderIndex: Int,
)

@Serializable
data class QuestionExamMappingSeedDto(
    val examId: String,
    val mappingType: String,
    val sourceReference: String,
)
