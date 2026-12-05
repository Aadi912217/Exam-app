package com.azanahmed.cadreprep.core.model

enum class PracticeMode(
    val title: String,
    val subtitle: String,
) {
    SUBJECT(
        title = "Subject Practice",
        subtitle = "Focus on one core subject with optional topic and attempt filters",
    ),
    TOPIC(
        title = "Topic Practice",
        subtitle = "Drill a specific syllabus topic inside a chosen subject",
    ),
    RANDOM(
        title = "Random Mixed Drill",
        subtitle = "Mix questions across one, multiple, or all subjects",
    ),
    DIFFICULTY(
        title = "Difficulty Practice",
        subtitle = "Target Easy, Medium, Hard, or mixed challenge questions",
    ),
    EXAM(
        title = "Exam-Specific Prep",
        subtitle = "Practice questions mapped for preparation toward an exam profile",
    ),
}

enum class DifficultyFilter(val label: String) {
    MIXED("Mixed"),
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard"),
}

enum class AttemptFilter(val label: String) {
    ALL("All Questions"),
    UNATTEMPTED_ONLY("Unattempted Only"),
    PREVIOUSLY_ATTEMPTED("Previously Attempted"),
}

enum class FeedbackMode(val label: String) {
    IMMEDIATE("Immediate Feedback"),
    CHECK_AT_END("Check at End"),
}

enum class PracticeSessionStatus {
    IN_PROGRESS,
    COMPLETED,
    ABANDONED,
}

enum class PracticeReviewFilter(val label: String) {
    ALL("All"),
    CORRECT("Correct"),
    INCORRECT("Incorrect"),
    UNANSWERED("Unanswered"),
}

data class PracticeSetupConfig(
    val mode: PracticeMode = PracticeMode.SUBJECT,
    val selectedSubjectIds: Set<String> = emptySet(),
    val selectedTopicId: String? = null,
    val selectedExamProfileId: String? = null,
    val difficultyFilter: DifficultyFilter = DifficultyFilter.MIXED,
    val attemptFilter: AttemptFilter = AttemptFilter.ALL,
    val feedbackMode: FeedbackMode = FeedbackMode.IMMEDIATE,
    val targetQuestionCount: Int = 10,
) {
    companion object {
        val QUESTION_COUNT_OPTIONS = listOf(10, 20, 30, 50)
    }
}

data class PracticeAnswer(
    val sessionId: String,
    val questionId: String,
    val selectedOptionId: String,
    val isCorrect: Boolean,
    val answeringDurationMs: Long,
    val answeredAtEpochMs: Long,
)

data class PracticeSession(
    val sessionId: String,
    val practiceMode: PracticeMode,
    val feedbackMode: FeedbackMode,
    val title: String,
    val filterSubjectIds: List<String>,
    val filterTopicId: String?,
    val filterExamId: String?,
    val difficultyFilter: DifficultyFilter,
    val attemptFilter: AttemptFilter,
    val orderedQuestionIds: List<String>,
    val currentQuestionIndex: Int,
    val status: PracticeSessionStatus,
    val totalQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long?,
    val accumulatedTimeMs: Long,
    val lastActiveAtEpochMs: Long,
) {
    val answeredCount: Int
        get() = correctCount + wrongCount

    val accuracyPercent: Int
        get() = if (totalQuestions <= 0) 0 else ((correctCount * 100.0) / totalQuestions).toInt()
}

data class PracticeReviewItem(
    val orderIndex: Int,
    val question: Question,
    val answer: PracticeAnswer?,
    val isBookmarked: Boolean,
)

data class PracticeSessionDetail(
    val session: PracticeSession,
    val items: List<PracticeReviewItem>,
) {
    val averageTimePerAnsweredMs: Long
        get() {
            val answered = items.mapNotNull { it.answer }
            if (answered.isEmpty()) return 0L
            return answered.sumOf { it.answeringDurationMs } / answered.size
        }
}
