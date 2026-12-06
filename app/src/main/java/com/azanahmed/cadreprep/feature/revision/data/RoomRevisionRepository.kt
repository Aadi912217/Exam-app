package com.azanahmed.cadreprep.feature.revision.data

import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.MistakeJoinedTuple
import com.azanahmed.cadreprep.core.database.dao.RevisionDao
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.feature.revision.domain.MistakeQuestionItem
import com.azanahmed.cadreprep.feature.revision.domain.MistakesSummary
import com.azanahmed.cadreprep.feature.revision.domain.RevisionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class RoomRevisionRepository(
    private val revisionDao: RevisionDao,
    private val questionRepository: QuestionRepository,
    private val dispatchers: AppDispatchers,
) : RevisionRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !questionRepository.isDebugContentAllowed

    override fun observeMistakesSummary(): Flow<MistakesSummary> =
        revisionDao.observeMistakeSummary(onlyVerifiedPublished)
            .map { tuple ->
                MistakesSummary(
                    activeMistakesCount = tuple.activeMistakesCount,
                    masteredCount = tuple.masteredCount,
                    allMissedCount = tuple.allMissedCount,
                    bookmarkCount = tuple.bookmarkCount,
                )
            }
            .flowOn(dispatchers.io)

    override fun observeMissedQuestions(): Flow<List<MistakeQuestionItem>> =
        revisionDao.observeAllMissedQuestions(onlyVerifiedPublished)
            .map { rows -> rows.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override suspend fun getRevisionCandidateQuestionIds(
        subjectId: String?,
        topicId: String?,
    ): List<String> = withContext(dispatchers.io) {
        revisionDao.getRevisionCandidateQuestionIds(
            onlyVerifiedPublished = onlyVerifiedPublished,
            subjectId = subjectId,
            topicId = topicId,
        )
    }

    private fun MistakeJoinedTuple.toDomain(): MistakeQuestionItem =
        MistakeQuestionItem(
            questionId = questionId,
            statement = statement,
            subjectId = subjectId,
            subjectName = subjectName,
            topicId = topicId,
            topicName = topicName,
            difficulty = difficulty,
            totalAttempts = totalAttempts,
            correctCount = correctCount,
            incorrectCount = incorrectCount,
            needsRevision = needsRevision,
            consecutiveCorrectRevision = consecutiveCorrectRevision,
            lastAttemptedAtEpochMs = lastAttemptedAtEpochMs,
            lastIncorrectAtEpochMs = lastIncorrectAtEpochMs,
            masteredAtEpochMs = masteredAtEpochMs,
            isBookmarked = isBookmarked,
        )
}
