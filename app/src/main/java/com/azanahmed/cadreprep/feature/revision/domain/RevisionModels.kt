package com.azanahmed.cadreprep.feature.revision.domain

import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.MistakeFilterStatus
import com.azanahmed.cadreprep.core.model.MistakeSortOrder
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.core.model.PracticeSession

data class MistakesSummary(
    val activeMistakesCount: Int = 0,
    val masteredCount: Int = 0,
    val allMissedCount: Int = 0,
    val bookmarkCount: Int = 0,
)

data class MistakeQuestionItem(
    val questionId: String,
    val statement: String,
    val subjectId: String,
    val subjectName: String,
    val topicId: String,
    val topicName: String,
    val difficulty: Difficulty,
    val totalAttempts: Int,
    val correctCount: Int,
    val incorrectCount: Int,
    val needsRevision: Boolean,
    val consecutiveCorrectRevision: Int,
    val lastAttemptedAtEpochMs: Long,
    val lastIncorrectAtEpochMs: Long?,
    val masteredAtEpochMs: Long?,
    val isBookmarked: Boolean,
) {
    val masteryStreakTarget: Int
        get() = Phase4Constants.MISTAKE_MASTERY_CONSECUTIVE_CORRECT
}

data class MistakesFilterState(
    val status: MistakeFilterStatus = MistakeFilterStatus.NEEDS_REVISION,
    val subjectId: String? = null,
    val topicId: String? = null,
    val sortOrder: MistakeSortOrder = MistakeSortOrder.MOST_RECENT,
)

interface RevisionRepository {
    fun observeMistakesSummary(): kotlinx.coroutines.flow.Flow<MistakesSummary>
    fun observeMissedQuestions(): kotlinx.coroutines.flow.Flow<List<MistakeQuestionItem>>
    suspend fun getRevisionCandidateQuestionIds(
        subjectId: String? = null,
        topicId: String? = null,
    ): List<String>
}

class StartMistakesRevisionUseCase(
    private val revisionRepository: RevisionRepository,
    private val practiceRepository: com.azanahmed.cadreprep.core.database.repository.PracticeRepository,
) {
    suspend operator fun invoke(
        subjectId: String? = null,
        topicId: String? = null,
        explicitQuestionIds: List<String>? = null,
        title: String = "Mistakes Revision",
    ): Result<PracticeSession> {
        val candidateIds = (explicitQuestionIds
            ?: revisionRepository.getRevisionCandidateQuestionIds(subjectId = subjectId, topicId = topicId))
            .distinct()
        return practiceRepository.createMistakesRevisionSession(
            questionIds = candidateIds,
            title = title,
        )
    }
}
