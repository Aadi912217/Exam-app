package com.azanahmed.cadreprep.feature.dailychallenge.domain

import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.core.model.Question
import kotlin.math.roundToInt

data class DailyChallengeSubjectMix(
    val subjectId: String,
    val subjectName: String,
    val questionCount: Int,
)

data class DailyChallengeSummary(
    val dateKey: String,
    val challengeId: String,
    val isAvailable: Boolean,
    val unavailableReason: String? = null,
    val eligibleQuestionCount: Int = 0,
    val requiredQuestionCount: Int = Phase4Constants.DAILY_CHALLENGE_QUESTION_COUNT,
    val questionCount: Int = 0,
    val status: DailyChallengeStatus = DailyChallengeStatus.NOT_STARTED,
    val practiceSessionId: String? = null,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val unansweredCount: Int = 0,
    val durationMs: Long = 0L,
    val isDevelopmentContent: Boolean = false,
    val subjectMix: List<DailyChallengeSubjectMix> = emptyList(),
    val completedAtEpochMs: Long? = null,
) {
    val answeredCount: Int
        get() = correctCount + wrongCount

    val accuracyPercent: Int
        get() = if (answeredCount <= 0) 0 else ((correctCount * 100.0) / answeredCount).roundToInt()
}

data class DailyStreakDay(
    val dateKey: String,
    val shortLabel: String,
    val isCompleted: Boolean,
    val isToday: Boolean,
)

data class StreakSummary(
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val totalCompletedDays: Int = 0,
    val completedToday: Boolean = false,
    val lastCompletedDateKey: String? = null,
    val recentDays: List<DailyStreakDay> = emptyList(),
)

data class DailyChallengeQuestionCandidate(
    val question: Question,
    val supportsTemporalExpiry: Boolean,
)

sealed interface DailyChallengeGenerationResult {
    data class Ready(
        val selectedQuestions: List<Question>,
        val isDevelopmentContent: Boolean,
    ) : DailyChallengeGenerationResult

    data class Unavailable(
        val eligibleCount: Int,
        val requiredCount: Int,
        val reason: String,
    ) : DailyChallengeGenerationResult
}

sealed interface DailyChallengeStartOutcome {
    data class OpenSession(val sessionId: String) : DailyChallengeStartOutcome
    data class AlreadyCompleted(val sessionId: String?) : DailyChallengeStartOutcome
}
