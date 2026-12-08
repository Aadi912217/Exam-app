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
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import kotlinx.coroutines.withContext

data class QuestionAttemptInput(
    val sourceType: AttemptSourceType,
    val sourceId: String,
    val question: Question,
    val selectedOptionId: String,
    val answeringDurationMs: Long,
    val answeredAtEpochMs: Long,
    val isMistakeRevision: Boolean,
    val ownerIdOverride: String? = null,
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

    suspend fun rebuildUserProgressForOwner(ownerId: String): Int
}

class RoomQuestionProgressRepository(
    private val database: CadrePrepDatabase,
    private val progressDao: ProgressDao,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
) : QuestionProgressRepository {

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override suspend fun recordAttempt(input: QuestionAttemptInput) {
        withContext(dispatchers.io) {
            val resolvedOwner = input.ownerIdOverride ?: currentOwnerId()
            database.withTransaction {
                recordAttemptInsideTransaction(input.copy(ownerIdOverride = resolvedOwner))
            }
        }
    }

    override suspend fun recordAttemptInsideTransaction(input: QuestionAttemptInput) {
        val ownerId = input.ownerIdOverride ?: activeOwnerProvider?.currentOwnerId() ?: OwnerScope.GUEST_OWNER_ID
        val entity = input.toEntity(ownerId)
        progressDao.upsertAttemptEvent(entity)
        recomputeQuestionProgressInsideTransaction(entity.questionId, ownerId)
        syncOutboxWriter?.enqueueAttemptEvent(ownerId, entity)
    }

    override suspend fun recordAttemptsInsideTransaction(inputs: List<QuestionAttemptInput>) {
        if (inputs.isEmpty()) return
        val fallbackOwner = activeOwnerProvider?.currentOwnerId() ?: OwnerScope.GUEST_OWNER_ID
        val entities = inputs.map { input ->
            val ownerId = input.ownerIdOverride ?: fallbackOwner
            input.toEntity(ownerId)
        }
        progressDao.upsertAttemptEvents(entities)
        entities.map { it.ownerId to it.questionId }.distinct().forEach { (ownerId, questionId) ->
            recomputeQuestionProgressInsideTransaction(questionId, ownerId)
        }
        entities.groupBy { it.ownerId }.forEach { (ownerId, ownerEntities) ->
            syncOutboxWriter?.enqueueAttemptEvents(ownerId, ownerEntities)
        }
    }

    override suspend fun deleteAttemptInsideTransaction(
        sourceType: AttemptSourceType,
        sourceId: String,
        questionId: String,
    ) {
        val ownerId = activeOwnerProvider?.currentOwnerId() ?: OwnerScope.GUEST_OWNER_ID
        val eventId = UserProgressReducer.makeEventId(
            sourceType = sourceType,
            sourceId = sourceId,
            questionId = questionId,
            ownerId = ownerId,
        )
        progressDao.deleteAttemptEventById(eventId)
        recomputeQuestionProgressInsideTransaction(questionId, ownerId)
    }

    override suspend fun rebuildAllUserProgress(): Int =
        rebuildUserProgressForOwner(currentOwnerId())

    override suspend fun rebuildUserProgressForOwner(ownerId: String): Int =
        withContext(dispatchers.io) {
            database.withTransaction {
                progressDao.clearAllUserProgress(ownerId)
                val allEvents = progressDao.getAllEventsOrdered(ownerId)
                val rebuilt = allEvents
                    .groupBy { it.questionId }
                    .mapNotNull { (questionId, events) ->
                        UserProgressReducer.reduce(questionId, events, ownerId = ownerId)
                    }
                if (rebuilt.isNotEmpty()) {
                    progressDao.upsertAllUserProgress(rebuilt)
                }
                rebuilt.size
            }
        }

    private suspend fun recomputeQuestionProgressInsideTransaction(
        questionId: String,
        ownerId: String,
    ) {
        val orderedEvents = progressDao.getEventsForQuestion(questionId, ownerId = ownerId)
        val reduced = UserProgressReducer.reduce(questionId, orderedEvents, ownerId = ownerId)
        if (reduced == null) {
            progressDao.deleteUserProgress(questionId, ownerId = ownerId)
        } else {
            progressDao.upsertUserProgress(reduced)
        }
    }

    private fun QuestionAttemptInput.toEntity(ownerId: String): QuestionAttemptEventEntity {
        val timestamp = answeredAtEpochMs.takeIf { it > 0L } ?: clock.nowEpochMs()
        val isCorrect = selectedOptionId == question.correctOptionId
        return QuestionAttemptEventEntity(
            eventId = UserProgressReducer.makeEventId(
                sourceType = sourceType,
                sourceId = sourceId,
                questionId = question.questionId,
                ownerId = ownerId,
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
            ownerId = ownerId,
            contentVersion = question.contentVersion,
            updatedAtEpochMs = timestamp,
        )
    }
}
