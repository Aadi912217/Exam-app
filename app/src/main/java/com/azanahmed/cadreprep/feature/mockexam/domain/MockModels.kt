package com.azanahmed.cadreprep.feature.mockexam.domain

import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.Question
import java.math.BigDecimal

enum class MockBlueprintType(val label: String) {
    OFFICIAL_VERIFIED("Official Pattern"),
    CUSTOM_SIMULATION("Custom Simulation"),
}

enum class MockBlueprintVerificationStatus {
    UNVERIFIED,
    VERIFIED,
}

enum class MockBlueprintPublicationStatus {
    DRAFT,
    PUBLISHED,
    ARCHIVED,
}

enum class MockAttemptStatus {
    READY,
    IN_PROGRESS,
    SUBMITTED,
    AUTO_SUBMITTED,
    ABANDONED,
    ;

    val isTerminal: Boolean
        get() = this == SUBMITTED || this == AUTO_SUBMITTED || this == ABANDONED

    val isSubmitted: Boolean
        get() = this == SUBMITTED || this == AUTO_SUBMITTED
}

enum class MockPaletteState(val label: String) {
    UNVISITED("Unvisited"),
    ANSWERED("Answered"),
    MARKED("Marked for Review"),
    ANSWERED_AND_MARKED("Answered & Marked"),
}

enum class MockReviewFilter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    INCORRECT("Incorrect"),
    UNANSWERED("Unanswered"),
    MARKED("Marked for Review"),
}

enum class ClockAnomalyType {
    NONE,
    CLOCK_MOVED_BACKWARD,
    CLOCK_MOVED_FORWARD,
    REBOOT_FALLBACK_CLAMPED,
}

enum class MockPassStatus {
    NOT_CONFIGURED,
    PASSED,
    FAILED,
}

data class MockAuthoritativeSource(
    val sourceId: String,
    val sourceTitle: String,
    val issuingAuthority: String,
    val officialUrl: String,
    val documentSection: String?,
    val verificationDateEpochMs: Long,
    val applicableExamNote: String,
)

data class MockQuestionConstraint(
    val subjectIds: Set<String> = emptySet(),
    val topicId: String? = null,
    val difficulty: Difficulty? = null,
    val examId: String? = null,
)

data class MockSectionBlueprint(
    val sectionId: String,
    val orderIndex: Int,
    val title: String,
    val questionCount: Int,
    val positiveMarks: BigDecimal,
    val negativeMarks: BigDecimal,
    val unattemptedMarks: BigDecimal = BigDecimal.ZERO,
    val sectionDurationSeconds: Int? = null,
    val constraint: MockQuestionConstraint = MockQuestionConstraint(),
)

data class MockExamBlueprint(
    val blueprintId: String,
    val examId: String?,
    val authorityId: String?,
    val title: String,
    val description: String,
    val blueprintType: MockBlueprintType,
    val verificationStatus: MockBlueprintVerificationStatus,
    val publicationStatus: MockBlueprintPublicationStatus,
    val durationSeconds: Int,
    val totalQuestions: Int,
    val defaultPositiveMarks: BigDecimal,
    val defaultNegativeMarks: BigDecimal,
    val unattemptedMarks: BigDecimal = BigDecimal.ZERO,
    val passingPercentage: BigDecimal? = null,
    val allowPauseExit: Boolean = true,
    val allowSectionJumping: Boolean = true,
    val sectionLocked: Boolean = false,
    val shuffleQuestions: Boolean = true,
    val instructionsText: String,
    val contentVersion: Int = 1,
    val sources: List<MockAuthoritativeSource> = emptyList(),
    val sections: List<MockSectionBlueprint> = emptyList(),
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
) {
    val isOfficialVerified: Boolean
        get() = blueprintType == MockBlueprintType.OFFICIAL_VERIFIED &&
            verificationStatus == MockBlueprintVerificationStatus.VERIFIED
}

data class CustomMockConfig(
    val title: String,
    val examId: String? = null,
    val authorityId: String? = null,
    val durationMinutes: Int,
    val questionCount: Int,
    val positiveMarks: BigDecimal,
    val negativeMarks: BigDecimal,
    val selectedSubjectIds: Set<String> = emptySet(),
    val difficulty: Difficulty? = null,
)

data class MockAttemptSection(
    val sectionId: String,
    val orderIndex: Int,
    val title: String,
    val questionCount: Int,
    val positiveMarks: BigDecimal,
    val negativeMarks: BigDecimal,
    val unattemptedMarks: BigDecimal,
)

data class MockAttemptAnswer(
    val attemptId: String,
    val questionId: String,
    val selectedOptionId: String?,
    val isMarkedForReview: Boolean,
    val visited: Boolean,
    val answeringDurationMs: Long,
    val updatedAtEpochMs: Long,
) {
    val paletteState: MockPaletteState
        get() = when {
            selectedOptionId != null && isMarkedForReview -> MockPaletteState.ANSWERED_AND_MARKED
            selectedOptionId != null -> MockPaletteState.ANSWERED
            isMarkedForReview -> MockPaletteState.MARKED
            else -> MockPaletteState.UNVISITED
        }
}

data class MockAttemptQuestion(
    val orderIndex: Int,
    val sectionIndex: Int,
    val sectionTitle: String,
    val question: Question,
    val answer: MockAttemptAnswer?,
    val isBookmarked: Boolean,
) {
    val paletteState: MockPaletteState
        get() = answer?.paletteState ?: MockPaletteState.UNVISITED
}

data class MockExamAttempt(
    val attemptId: String,
    val blueprintId: String?,
    val blueprintType: MockBlueprintType,
    val verificationStatus: MockBlueprintVerificationStatus,
    val examId: String?,
    val authorityId: String?,
    val title: String,
    val durationSeconds: Int,
    val totalQuestions: Int,
    val defaultPositiveMarks: BigDecimal,
    val defaultNegativeMarks: BigDecimal,
    val unattemptedMarks: BigDecimal,
    val passingPercentage: BigDecimal?,
    val allowPauseExit: Boolean,
    val sectionLocked: Boolean,
    val authoritativeSourceSummary: String?,
    val status: MockAttemptStatus,
    val currentQuestionIndex: Int,
    val startedAtEpochMs: Long?,
    val startedElapsedRealtimeMs: Long?,
    val startedBootCount: Int?,
    val deadlineEpochMs: Long?,
    val lastKnownRemainingMs: Long,
    val lastUpdatedElapsedRealtimeMs: Long?,
    val lastUpdatedEpochMs: Long?,
    val submittedAtEpochMs: Long?,
    val timeUsedSeconds: Int,
    val clockAnomalyDetected: Boolean,
    val clockAnomalyReason: String?,
    val isDevelopmentSimulation: Boolean,
    val rawScore: BigDecimal?,
    val maxScore: BigDecimal?,
    val percentageScore: BigDecimal?,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val createdAtEpochMs: Long,
)

data class MockAttemptDetail(
    val attempt: MockExamAttempt,
    val sections: List<MockAttemptSection>,
    val questions: List<MockAttemptQuestion>,
)

data class MockAttemptSectionScore(
    val sectionIndex: Int,
    val sectionTitle: String,
    val totalQuestions: Int,
    val answeredCount: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val markedForReviewCount: Int,
    val positiveMarksRule: BigDecimal,
    val negativeMarksRule: BigDecimal,
    val positiveMarksEarned: BigDecimal,
    val negativeMarksDeducted: BigDecimal,
    val unattemptedMarksTotal: BigDecimal,
    val netScore: BigDecimal,
    val maxScore: BigDecimal,
    val totalPercentage: BigDecimal,
    val attemptedAccuracyPercentage: BigDecimal?,
)

data class MockAttemptResult(
    val attemptId: String,
    val status: MockAttemptStatus,
    val totalQuestions: Int,
    val answeredCount: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val markedForReviewCount: Int,
    val positiveMarksEarned: BigDecimal,
    val negativeMarksDeducted: BigDecimal,
    val unattemptedMarksTotal: BigDecimal,
    val netScore: BigDecimal,
    val maxScore: BigDecimal,
    val overallPercentage: BigDecimal,
    val attemptedAccuracyPercentage: BigDecimal?,
    val passingPercentage: BigDecimal?,
    val passStatus: MockPassStatus,
    val timeUsedSeconds: Int,
    val durationSeconds: Int,
    val sectionScores: List<MockAttemptSectionScore>,
)

data class ClockRecoveryResult(
    val remainingMs: Long,
    val isExpired: Boolean,
    val elapsedUsedSeconds: Int,
    val anomalyType: ClockAnomalyType,
    val anomalyReason: String?,
)
