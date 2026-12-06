package com.azanahmed.cadreprep.feature.mockexam.domain

import java.math.BigDecimal

sealed interface BlueprintValidationResult {
    data object Valid : BlueprintValidationResult
    data class Invalid(val reasons: List<String>) : BlueprintValidationResult
}

class MockBlueprintValidator {

    fun validateBlueprint(
        blueprint: MockExamBlueprint,
        availableUniqueQuestionCount: Int? = null,
    ): BlueprintValidationResult {
        val reasons = mutableListOf<String>()
        if (blueprint.title.isBlank()) {
            reasons += "Blueprint title cannot be blank."
        }
        if (blueprint.durationSeconds <= 0) {
            reasons += "Duration must be greater than zero seconds."
        }
        if (blueprint.totalQuestions <= 0) {
            reasons += "Total questions must be greater than zero."
        }
        if (blueprint.defaultPositiveMarks <= BigDecimal.ZERO) {
            reasons += "Positive marks per correct answer must be greater than 0."
        }
        if (blueprint.defaultNegativeMarks < BigDecimal.ZERO) {
            reasons += "Negative marks deduction cannot be negative."
        }
        if (blueprint.passingPercentage != null) {
            if (blueprint.passingPercentage < BigDecimal.ZERO ||
                blueprint.passingPercentage > BigDecimal("100")
            ) {
                reasons += "Passing percentage must be between 0 and 100."
            }
        }
        if (blueprint.sections.isEmpty()) {
            reasons += "Blueprint must define at least one section."
        } else {
            val sectionSum = blueprint.sections.sumOf { it.questionCount }
            if (sectionSum != blueprint.totalQuestions) {
                reasons += "Sum of section question counts ($sectionSum) must equal totalQuestions (${blueprint.totalQuestions})."
            }
            blueprint.sections.forEach { section ->
                if (section.title.isBlank()) {
                    reasons += "Section title cannot be blank."
                }
                if (section.questionCount <= 0) {
                    reasons += "Section '${section.title}' must require at least 1 question."
                }
                if (section.positiveMarks <= BigDecimal.ZERO) {
                    reasons += "Section '${section.title}' positive marks must be greater than 0."
                }
                if (section.negativeMarks < BigDecimal.ZERO) {
                    reasons += "Section '${section.title}' negative marks deduction cannot be negative."
                }
            }
        }
        if (blueprint.blueprintType == MockBlueprintType.OFFICIAL_VERIFIED) {
            if (blueprint.verificationStatus != MockBlueprintVerificationStatus.VERIFIED) {
                reasons += "Official blueprint requires VERIFIED status."
            }
            if (blueprint.sources.isEmpty()) {
                reasons += "Official blueprint requires at least one authoritative source citation."
            }
            blueprint.sources.forEach { source ->
                if (source.sourceTitle.isBlank() ||
                    source.issuingAuthority.isBlank() ||
                    !source.officialUrl.startsWith("https://") ||
                    source.verificationDateEpochMs <= 0L
                ) {
                    reasons += "Official source '${source.sourceTitle}' has incomplete verification metadata."
                }
            }
        }
        if (availableUniqueQuestionCount != null && availableUniqueQuestionCount < blueprint.totalQuestions) {
            reasons += "Requested ${blueprint.totalQuestions} unique questions, but only $availableUniqueQuestionCount matching questions are available."
        }
        return if (reasons.isEmpty()) {
            BlueprintValidationResult.Valid
        } else {
            BlueprintValidationResult.Invalid(reasons)
        }
    }

    fun validateCustomConfig(
        config: CustomMockConfig,
        availableUniqueQuestionCount: Int,
    ): BlueprintValidationResult {
        val reasons = mutableListOf<String>()
        if (config.title.isBlank()) {
            reasons += "Simulation title cannot be blank."
        }
        if (config.durationMinutes <= 0) {
            reasons += "Duration must be at least 1 minute."
        }
        if (config.questionCount <= 0) {
            reasons += "Question count must be at least 1."
        }
        if (config.positiveMarks <= BigDecimal.ZERO) {
            reasons += "Marks per correct answer must be greater than 0."
        }
        if (config.negativeMarks < BigDecimal.ZERO) {
            reasons += "Negative marks deduction cannot be negative."
        }
        if (availableUniqueQuestionCount <= 0) {
            reasons += "No matching questions are currently available for the selected filters."
        } else if (config.questionCount > availableUniqueQuestionCount) {
            reasons += "Requested ${config.questionCount} unique questions, but only $availableUniqueQuestionCount matching questions are available."
        }
        return if (reasons.isEmpty()) {
            BlueprintValidationResult.Valid
        } else {
            BlueprintValidationResult.Invalid(reasons)
        }
    }
}
