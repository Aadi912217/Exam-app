package com.azanahmed.cadreprep.core.model

enum class Difficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
}

enum class VerificationStatus {
    DRAFT,
    UNDER_REVIEW,
    VERIFIED,
    FLAGGED,
    RETIRED,
}

enum class PublicationStatus {
    UNPUBLISHED,
    PUBLISHED,
    ARCHIVED,
}

enum class QuestionMappingType(val label: String) {
    OFFICIAL_SYLLABUS("Official Syllabus Mapping"),
    GENERAL_PREP("General Preparation Relevance"),
}

data class QuestionOption(
    val optionId: String,
    val questionId: String,
    val label: String,
    val text: String,
    val orderIndex: Int,
)

data class QuestionExamMapping(
    val questionId: String,
    val examId: String,
    val mappingType: QuestionMappingType,
    val sourceReference: String,
)

data class Question(
    val questionId: String,
    val statement: String,
    val options: List<QuestionOption>,
    val correctOptionId: String,
    val explanation: String,
    val distractorExplanation: String,
    val subjectId: String,
    val subjectName: String = "",
    val topicId: String,
    val topicName: String = "",
    val difficulty: Difficulty,
    val language: String = "en",
    val associatedExamMappings: List<QuestionExamMapping> = emptyList(),
    val sourceReference: String,
    val sourceTitle: String,
    val sourceLocation: String?,
    val verificationStatus: VerificationStatus,
    val publicationStatus: PublicationStatus,
    val contentVersion: Int,
    val createdAtEpochMs: Long,
    val lastVerifiedAtEpochMs: Long,
    val effectiveDateEpochMs: Long? = null,
    val publishedAtEpochMs: Long? = null,
    val reviewDueAtEpochMs: Long? = null,
    val packId: String,
    val normalizedStemHash: String,
) {
    val isDevelopmentSample: Boolean
        get() = verificationStatus != VerificationStatus.VERIFIED ||
            publicationStatus != PublicationStatus.PUBLISHED

    val isProductionApproved: Boolean
        get() = verificationStatus == VerificationStatus.VERIFIED &&
            publicationStatus == PublicationStatus.PUBLISHED
}
