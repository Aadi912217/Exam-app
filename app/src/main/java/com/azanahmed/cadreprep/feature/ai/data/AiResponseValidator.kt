package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanActionType
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanDraft
import kotlinx.serialization.json.Json

object AiResponseValidator {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
    }

    private val fabricatedWeightagePattern = Regex(
        "\\b(?:official(?:ly)?\\s+(?:fpsc|ppsc|nts|etea|kppsc)\\s+weightage|guaranteed\\s+\\d+%|confirmed\\s+exam\\s+weightage)\\b",
        RegexOption.IGNORE_CASE,
    )

    private val htmlTagPattern = Regex("</?[a-zA-Z][^>]*>")

    fun sanitizeDisplayText(raw: String): String {
        val withoutHtml = raw.replace(htmlTagPattern, "")
        return withoutHtml
            .replace("\r\n", "\n")
            .replace(Regex("\n{3,}"), "\n\n")
            .trim()
    }

    fun parseAndValidateStudyPlan(
        rawJson: String,
        modelId: String,
        validSubjectIds: Set<String>,
        validTopicIds: Set<String>,
        topicToSubjectMap: Map<String, String>,
        expectedMaxDays: Int,
    ): Result<StudyPlanDraft> {
        val cleaned = rawJson.trim()
        if (cleaned.isEmpty()) {
            return Result.failure(IllegalArgumentException("Empty structured study plan response."))
        }

        val parsed = runCatching {
            json.decodeFromString<StudyPlanDraft>(cleaned)
        }.getOrElse { error ->
            return Result.failure(IllegalArgumentException("Malformed study plan JSON: ${error.message}", error))
        }

        if (parsed.planTitle.isBlank() || parsed.summary.isBlank()) {
            return Result.failure(IllegalArgumentException("Study plan is missing title or summary."))
        }
        if (parsed.days.isEmpty() || parsed.days.size > expectedMaxDays.coerceIn(1, 7)) {
            return Result.failure(
                IllegalArgumentException("Study plan must contain between 1 and $expectedMaxDays day items."),
            )
        }
        if (fabricatedWeightagePattern.containsMatchIn(parsed.summary) ||
            parsed.days.any { fabricatedWeightagePattern.containsMatchIn(it.rationale) }
        ) {
            return Result.failure(
                IllegalArgumentException("Study plan cited unverified official exam weightages."),
            )
        }

        val validatedDays = parsed.days.mapIndexed { index, item ->
            val dayNum = if (item.dayNumber in 1..7) item.dayNumber else index + 1
            if (item.focusTitle.isBlank() || item.rationale.isBlank()) {
                return Result.failure(IllegalArgumentException("Day $dayNum is missing title or rationale."))
            }
            if (item.estimatedMinutes !in 5..180) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum minutes (${item.estimatedMinutes}) outside safe 5..180 range."),
                )
            }
            if (item.recommendedQuestions !in 0..60) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum question count (${item.recommendedQuestions}) outside safe 0..60 range."),
                )
            }

            val cleanSubjectId = item.subjectId?.takeIf { it.isNotBlank() }
            val cleanTopicId = item.topicId?.takeIf { it.isNotBlank() }

            if (cleanSubjectId != null && cleanSubjectId !in validSubjectIds) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum referenced unknown subjectId: $cleanSubjectId"),
                )
            }
            if (cleanTopicId != null && cleanTopicId !in validTopicIds) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum referenced unknown topicId: $cleanTopicId"),
                )
            }
            if (cleanTopicId != null && cleanSubjectId != null) {
                val expectedSubject = topicToSubjectMap[cleanTopicId]
                if (expectedSubject != null && expectedSubject != cleanSubjectId) {
                    return Result.failure(
                        IllegalArgumentException("Topic $cleanTopicId does not belong to subject $cleanSubjectId."),
                    )
                }
            }
            if (item.actionType == StudyPlanActionType.PRACTICE_TOPIC && cleanTopicId == null) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum selected PRACTICE_TOPIC without a valid topicId."),
                )
            }
            if (item.actionType == StudyPlanActionType.PRACTICE_SUBJECT && cleanSubjectId == null) {
                return Result.failure(
                    IllegalArgumentException("Day $dayNum selected PRACTICE_SUBJECT without a valid subjectId."),
                )
            }

            item.copy(
                dayNumber = dayNum,
                dayLabel = item.dayLabel.ifBlank { "Day $dayNum" },
                focusTitle = sanitizeDisplayText(item.focusTitle),
                subjectId = cleanSubjectId ?: cleanTopicId?.let { topicToSubjectMap[it] },
                topicId = cleanTopicId,
                rationale = sanitizeDisplayText(item.rationale),
            )
        }

        val defaultCaution =
            "AI-suggested study schedule for guidance only. Always verify official syllabus notices and exam dates on authority websites."
        return Result.success(
            parsed.copy(
                planTitle = sanitizeDisplayText(parsed.planTitle),
                summary = sanitizeDisplayText(parsed.summary),
                dailyMinutesTarget = parsed.dailyMinutesTarget.coerceIn(15, 180),
                days = validatedDays,
                cautionNote = sanitizeDisplayText(parsed.cautionNote).ifBlank { defaultCaution },
                modelId = modelId,
                promptVersion = AiPolicyConstants.PROMPT_VERSION,
            ),
        )
    }
}
