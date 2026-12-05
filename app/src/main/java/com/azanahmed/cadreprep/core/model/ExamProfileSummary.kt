package com.azanahmed.cadreprep.core.model

enum class PatternVerificationStatus {
    UNVERIFIED_PENDING_OFFICIAL_SOURCE,
    VERIFIED,
}

data class ExamProfileSummary(
    val id: String,
    val authorityId: String,
    val title: String,
    val categoryTag: String,
    val targetCandidates: String,
    val description: String,
    val preparationFocusAreas: List<String>,
    val patternVerificationStatus: PatternVerificationStatus =
        PatternVerificationStatus.UNVERIFIED_PENDING_OFFICIAL_SOURCE,
    val officialSourceUrl: String,
)
