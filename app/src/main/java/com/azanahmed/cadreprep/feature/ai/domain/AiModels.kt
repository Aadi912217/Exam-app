package com.azanahmed.cadreprep.feature.ai.domain

import com.azanahmed.cadreprep.core.model.AiArtifactType
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.VerificationStatus
import kotlinx.serialization.Serializable

enum class AiErrorKind {
    OFFLINE,
    AI_DISABLED,
    CONSENT_REQUIRED,
    APP_CHECK_REJECTED,
    QUOTA_EXCEEDED,
    FIREBASE_UNCONFIGURED,
    TRANSIENT_UNAVAILABLE,
    INVALID_STRUCTURED_RESPONSE,
    POLICY_BLOCKED,
    RATE_LIMIT_COOLDOWN,
    CANCELLED,
    UNKNOWN,
}

data class AiFailure(
    val kind: AiErrorKind,
    val userMessage: String,
    val technicalReason: String? = null,
)

enum class AiQuickPrompt(val label: String, val instruction: String) {
    WHY_CORRECT(
        label = "Why is this correct?",
        instruction = "Explain clearly why the correct option is right, connecting directly to the question stem and reference.",
    ),
    WHY_OTHERS_WRONG(
        label = "Why other options are wrong",
        instruction = "Briefly contrast each incorrect option against the correct option so I avoid confusion.",
    ),
    SIMPLIFY_CONCEPT(
        label = "Simplify step by step",
        instruction = "Break down the underlying concept step by step in plain, memorable language for exam revision.",
    ),
    COMMON_TRAP(
        label = "Common exam trap",
        instruction = "Highlight the most common distractor trap or misconception tested by this question.",
    ),
}

enum class AiTurnRole {
    USER,
    MODEL,
}

data class AiConversationTurn(
    val role: AiTurnRole,
    val text: String,
    val modelId: String? = null,
)

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Loading : AiStreamState
    data class Streaming(
        val partialText: String,
        val modelId: String,
    ) : AiStreamState

    data class Success(
        val fullText: String,
        val modelId: String,
        val turns: List<AiConversationTurn>,
    ) : AiStreamState

    data class Error(
        val failure: AiFailure,
        val priorTurns: List<AiConversationTurn> = emptyList(),
    ) : AiStreamState
}

data class AiQuestionContext(
    val questionId: String,
    val statement: String,
    val options: List<Pair<String, String>>,
    val correctOptionId: String,
    val selectedOptionId: String?,
    val explanation: String,
    val distractorExplanation: String,
    val subjectId: String,
    val subjectName: String,
    val topicId: String,
    val topicName: String,
    val difficulty: Difficulty,
    val sourceTitle: String,
    val sourceReference: String,
    val verificationStatus: VerificationStatus,
    val publicationStatus: PublicationStatus,
    val isDevelopmentSample: Boolean,
) {
    companion object {
        fun fromQuestion(
            question: Question,
            selectedOptionId: String?,
        ): AiQuestionContext = AiQuestionContext(
            questionId = question.questionId,
            statement = question.statement,
            options = question.options.sortedBy { it.orderIndex }.map { it.label to it.text },
            correctOptionId = question.correctOptionId,
            selectedOptionId = selectedOptionId,
            explanation = question.explanation,
            distractorExplanation = question.distractorExplanation,
            subjectId = question.subjectId,
            subjectName = question.subjectName.ifBlank { question.subjectId },
            topicId = question.topicId,
            topicName = question.topicName.ifBlank { question.topicId },
            difficulty = question.difficulty,
            sourceTitle = question.sourceTitle,
            sourceReference = question.sourceReference,
            verificationStatus = question.verificationStatus,
            publicationStatus = question.publicationStatus,
            isDevelopmentSample = question.isDevelopmentSample,
        )
    }
}

enum class StudyPlanFocusPreference(
    val label: String,
    val promptGuidance: String,
) {
    BALANCED_SEVEN_DAY(
        label = "7-Day Balanced",
        promptGuidance = "Balance weak topics, mistake revision, and broad syllabus coverage across 7 days.",
    ),
    WEAK_TOPICS_FIRST(
        label = "Weak Topics Priority",
        promptGuidance = "Prioritize qualified weak topics early in the week alongside mistake reinforcement.",
    ),
    MISTAKES_AND_SPEED(
        label = "Mistakes & Speed",
        promptGuidance = "Focus heavily on clearing active mistake backlogs and practicing timed drills.",
    ),
    HIGH_YIELD_REVISION(
        label = "High-Yield Revision",
        promptGuidance = "Mix topic drills, daily challenges, and mock blueprint practice for comprehensive readiness.",
    ),
}

@Serializable
enum class StudyPlanActionType {
    PRACTICE_TOPIC,
    REVISE_MISTAKES,
    PRACTICE_SUBJECT,
    DAILY_CHALLENGE,
    MOCK_BLUEPRINT,
}

@Serializable
data class StudyPlanDayItem(
    val dayNumber: Int,
    val dayLabel: String,
    val focusTitle: String,
    val actionType: StudyPlanActionType,
    val subjectId: String? = null,
    val topicId: String? = null,
    val estimatedMinutes: Int,
    val recommendedQuestions: Int,
    val rationale: String,
)

@Serializable
data class StudyPlanDraft(
    val planTitle: String,
    val summary: String,
    val dailyMinutesTarget: Int,
    val days: List<StudyPlanDayItem>,
    val cautionNote: String,
    val modelId: String = "",
    val promptVersion: String = AiPolicyConstants.PROMPT_VERSION,
)

enum class StudyMaterialStyle(
    val label: String,
    val guidance: String,
) {
    CONCEPT_NOTES(
        label = "Structured Notes",
        guidance = "Produce concise, bulleted exam-oriented revision notes covering definitions, key milestones, and distinctions.",
    ),
    STEP_BY_STEP_RULES(
        label = "Step-by-Step Rules",
        guidance = "Break down formulas, rules, or structured frameworks step by step with short worked illustrations.",
    ),
    COMMON_TRAPS(
        label = "Mistakes & Traps",
        guidance = "Summarize high-frequency confusions, near-synonyms, dates/provisions, or calculation pitfalls candidates must verify.",
    ),
}

@Serializable
data class StudyMaterialNote(
    val title: String,
    val subjectId: String,
    val subjectName: String,
    val topicId: String,
    val topicName: String,
    val markdownBody: String,
    val supportsTemporalCaution: Boolean,
    val modelId: String,
    val promptVersion: String = AiPolicyConstants.PROMPT_VERSION,
)

data class SavedAiArtifactSummary(
    val artifactId: String,
    val artifactType: AiArtifactType,
    val title: String,
    val subjectId: String?,
    val topicId: String?,
    val contentJson: String,
    val summaryText: String,
    val modelId: String,
    val promptVersion: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

data class AiOutputReportInput(
    val featureSurface: com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface,
    val reason: com.azanahmed.cadreprep.core.model.AiOutputReportReason,
    val optionalNote: String = "",
    val subjectId: String? = null,
    val topicId: String? = null,
    val questionId: String? = null,
    val modelId: String = AiPolicyConstants.PRIMARY_MODEL_ID,
    val promptVersion: String = AiPolicyConstants.PROMPT_VERSION,
)

sealed interface AiOutputReportSubmissionResult {
    val reportId: String
    val message: String

    data class Submitted(
        override val reportId: String,
        override val message: String,
    ) : AiOutputReportSubmissionResult

    data class SavedOffline(
        override val reportId: String,
        override val message: String,
    ) : AiOutputReportSubmissionResult

    data class Failed(
        override val reportId: String,
        override val message: String,
    ) : AiOutputReportSubmissionResult
}
