package com.azanahmed.cadreprep.feature.ai.data

import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanFocusPreference
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import kotlin.math.roundToInt

data class MinimizedWeakTopicInput(
    val topicId: String,
    val subjectId: String,
    val topicName: String,
    val accuracyPercent: Int,
)

data class MinimizedSubjectInput(
    val subjectId: String,
    val subjectName: String,
    val accuracyPercent: Int,
    val attemptedQuestions: Int,
)

data class MinimizedStudyPlanInput(
    val targetDays: Int,
    val dailyMinutesBudget: Int,
    val userDailyQuestionTarget: Int,
    val focusPreference: StudyPlanFocusPreference,
    val activeMistakesCount: Int,
    val weakTopics: List<MinimizedWeakTopicInput>,
    val subjects: List<MinimizedSubjectInput>,
    val validSubjectIds: Set<String>,
    val validTopicIds: Set<String>,
    val topicToSubjectMap: Map<String, String>,
    val selectedAuthorityShortNames: List<String>,
)

class AiPolicyBlockedException(message: String) : IllegalStateException(message)

object AiPrivacySanitizer {

    private val emailRegex = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val cnicRegex = Regex("\\b\\d{5}-?\\d{7}-?\\d\\b")
    private val phoneRegex = Regex("(?:\\+92[-\\s]?3\\d{2}|03\\d{2})[-\\s]?\\d{7}\\b")

    fun sanitizeUserInput(raw: String): String {
        val trimmed = raw.trim().take(AiPolicyConstants.MAX_FOLLOW_UP_CHARS)
        return trimmed
            .replace(emailRegex, "[redacted-email]")
            .replace(cnicRegex, "[redacted-id]")
            .replace(phoneRegex, "[redacted-phone]")
            .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), " ")
    }

    fun validateQuestionEligibilityForRemoteAi(
        context: AiQuestionContext,
        isDebugContentAllowed: Boolean,
    ): Result<Unit> {
        if (context.verificationStatus == VerificationStatus.RETIRED ||
            context.publicationStatus == PublicationStatus.ARCHIVED
        ) {
            return Result.failure(
                AiPolicyBlockedException("Retired or archived questions cannot be sent to the AI Tutor."),
            )
        }
        if (!isDebugContentAllowed && context.isDevelopmentSample) {
            return Result.failure(
                AiPolicyBlockedException(
                    "Unverified or development sample questions are blocked from remote AI requests in production builds.",
                ),
            )
        }
        return Result.success(Unit)
    }

    fun buildMinimizedStudyPlanInput(
        overview: AnalyticsOverview,
        subjects: List<Subject>,
        topics: List<Topic>,
        selectedAuthorityShortNames: List<String>,
        dailyQuestionTarget: Int,
        dailyMinutesBudget: Int,
        targetDays: Int,
        focusPreference: StudyPlanFocusPreference,
    ): MinimizedStudyPlanInput {
        val activeSubjects = subjects.filter { it.active }
        val activeTopics = topics.filter { it.active }
        val topicSubjectMap = activeTopics.associate { it.id to it.subjectId }

        val minimizedWeakTopics = overview.weakTopics
            .take(6)
            .map { wt ->
                MinimizedWeakTopicInput(
                    topicId = wt.topicId,
                    subjectId = wt.subjectId,
                    topicName = wt.topicName,
                    accuracyPercent = wt.accuracyPercent.roundToInt(),
                )
            }

        val minimizedSubjects = if (overview.subjectStats.isNotEmpty()) {
            overview.subjectStats.take(10).map { s ->
                MinimizedSubjectInput(
                    subjectId = s.subjectId,
                    subjectName = s.subjectName,
                    accuracyPercent = s.accuracyPercent.roundToInt(),
                    attemptedQuestions = s.distinctQuestions,
                )
            }
        } else {
            activeSubjects.take(10).map { s ->
                MinimizedSubjectInput(
                    subjectId = s.id,
                    subjectName = s.name,
                    accuracyPercent = 0,
                    attemptedQuestions = 0,
                )
            }
        }

        return MinimizedStudyPlanInput(
            targetDays = targetDays.coerceIn(3, 7),
            dailyMinutesBudget = dailyMinutesBudget.coerceIn(15, 180),
            userDailyQuestionTarget = dailyQuestionTarget.coerceIn(5, 60),
            focusPreference = focusPreference,
            activeMistakesCount = overview.activeMistakesCount.coerceAtLeast(0),
            weakTopics = minimizedWeakTopics,
            subjects = minimizedSubjects,
            validSubjectIds = activeSubjects.map { it.id }.toSet(),
            validTopicIds = activeTopics.map { it.id }.toSet(),
            topicToSubjectMap = topicSubjectMap,
            selectedAuthorityShortNames = selectedAuthorityShortNames
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .take(6),
        )
    }
}
