package com.azanahmed.cadreprep.core.database.repository

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.ProgressDao
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.domain.UserProgressReducer
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.Question
import kotlinx.coroutines.withContext

data class QuestionAttemptInput(
    val sourceType: AttemptSourceType,
    val sourceId: String,
    val question: Question,
    val selectedOptionId: String,
    val answeringDurationMs: Long,
    val answeredAtEpochMs: Long,
    val isMistakeRevision: Boolean,
)

interface QuestionProgressRepository {

    suspend fun recordAttempt(input: QuestionAttemptInput)

    suspend fun recordAttemptInsideTransaction(input: QuestionAttemptInput)

    suspend fun recordAttemptsInsideTransaction(inputs: List<QuestionAttemptInput>)

    suspend fun deleteAttemptInsideTransaction(
        sourceType: AttemptSourceType,
        sourceId: String,
        questionId: String,
    )

    suspend fun rebuildAllUserProgress(): Int
}

class RoomQuestionProgressRepository(
    private val database: CadrePrepDatabase,
    private val progressDao: ProgressDao,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) : QuestionProgressRepository {

    override suspend fun recordAttempt(input: QuestionAttemptInput) {
        withContext(dispatchers.io) {
            database.withTransaction {
                recordAttemptInsideTransaction(input)
            }
        }
    }

    override suspend fun recordAttemptInsideTransaction(input: QuestionAttemptInput) {
        val entity = input.toEntity()
        progressDao.upsertAttemptEvent(entity)
        recomputeQuestionProgressInsideTransaction(entity.questionId)
    }

    override suspend fun recordAttemptsInsideTransaction(inputs: List<QuestionAttemptInput>) {
        if (inputs.isEmpty()) return
        val entities = inputs.map { it.toEntity() }
        progressDao.upsertAttemptEvents(entities)
        entities.map { it.questionId }.distinct().forEach { questionId ->
            recomputeQuestionProgressInsideTransaction(questionId)
        }
    }

    override suspend fun deleteAttemptInsideTransaction(
        sourceType: AttemptSourceType,
        sourceId: String,
        questionId: String,
    ) {
        val eventId = UserProgressReducer.makeEventId(sourceType, sourceId, questionId)
        progressDao.deleteAttemptEventById(eventId)
        recomputeQuestionProgressInsideTransaction(questionId)
    }

    override suspend fun rebuildAllUserProgress(): Int = withContext(dispatchers.io) {
        database.withTransaction {
            progressDao.clearAllUserProgress()
            val allEvents = progressDao.getAllEventsOrdered()
            val rebuilt = allEvents
                .groupBy { it.questionId }
                .mapNotNull { (questionId, events) ->
                    UserProgressReducer.reduce(questionId, events)
                }
            if (rebuilt.isNotEmpty()) {
                progressDao.upsertAllUserProgress(rebuilt)
            }
            rebuilt.size
        }
    }

    private suspend fun recomputeQuestionProgressInsideTransaction(questionId: String) {
        val orderedEvents = progressDao.getEventsForQuestion(questionId)
        val reduced = UserProgressReducer.reduce(questionId, orderedEvents)
        if (reduced == null) {
            progressDao.deleteUserProgress(questionId)
        } else {
            progressDao.upsertUserProgress(reduced)
        }
    }

    private fun QuestionAttemptInput.toEntity(): QuestionAttemptEventEntity {
        val timestamp = answeredAtEpochMs.takeIf { it > 0L } ?: clock.nowEpochMs()
        val isCorrect = selectedOptionId == question.correctOptionId
        return QuestionAttemptEventEntity(
            eventId = UserProgressReducer.makeEventId(
                sourceType = sourceType,
                sourceId = sourceId,
                questionId = question.questionId,
            ),
            sourceType = sourceType,
            sourceId = sourceId,
            questionId = question.questionId,
            subjectId = question.subjectId,
            topicId = question.topicId,
            difficulty = question.difficulty,
            selectedOptionId = selectedOptionId,
            isCorrect = isCorrect,
            answeringDurationMs = answeringDurationMs.coerceAtLeast(0L),
            answeredAtEpochMs = timestamp,
            karachiDateKey = KarachiTime.dateKeyForEpochMs(timestamp),
            isMistakeRevision = isMistakeRevision,
            isDevelopmentContent = question.isDevelopmentSample,
            verificationStatusSnapshot = question.verificationStatus,
            publicationStatusSnapshot = question.publicationStatus,
        )
    }
}
