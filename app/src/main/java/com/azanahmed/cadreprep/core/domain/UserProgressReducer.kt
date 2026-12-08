package com.azanahmed.cadreprep.core.domain

import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.UserProgressEntity
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.Phase4Constants

/**
 * Pure deterministic reducer deriving per-question [UserProgressEntity] state
 * exclusively from chronologically ordered [QuestionAttemptEventEntity] records.
 */
object UserProgressReducer {

    fun makeEventId(
        sourceType: AttemptSourceType,
        sourceId: String,
        questionId: String,
        ownerId: String = OwnerScope.GUEST_OWNER_ID,
    ): String = if (OwnerScope.isGuest(ownerId)) {
        "${sourceType.name}:$sourceId:$questionId"
    } else {
        "$ownerId:${sourceType.name}:$sourceId:$questionId"
    }

    fun reduce(
        questionId: String,
        events: List<QuestionAttemptEventEntity>,
        ownerId: String = events.firstOrNull()?.ownerId ?: OwnerScope.GUEST_OWNER_ID,
    ): UserProgressEntity? {
        if (events.isEmpty()) return null

        val ordered = events.sortedWith(
            compareBy<QuestionAttemptEventEntity> { it.answeredAtEpochMs }
                .thenBy { it.eventId },
        )

        var correctCount = 0
        var incorrectCount = 0
        var totalDurationMs = 0L
        var needsRevision = false
        var consecutiveCorrectRevision = 0
        var lastIncorrectAtEpochMs: Long? = null
        var masteredAtEpochMs: Long? = null
        var isDevelopmentContent = false

        ordered.forEach { event ->
            totalDurationMs += event.answeringDurationMs.coerceAtLeast(0L)
            if (event.isDevelopmentContent) {
                isDevelopmentContent = true
            }

            if (event.isCorrect) {
                correctCount += 1
                if (needsRevision && event.isMistakeRevision) {
                    consecutiveCorrectRevision += 1
                    if (consecutiveCorrectRevision >= Phase4Constants.MISTAKE_MASTERY_CONSECUTIVE_CORRECT) {
                        needsRevision = false
                        masteredAtEpochMs = event.answeredAtEpochMs
                    }
                }
            } else {
                incorrectCount += 1
                needsRevision = true
                consecutiveCorrectRevision = 0
                lastIncorrectAtEpochMs = event.answeredAtEpochMs
                masteredAtEpochMs = null
            }
        }

        val latest = ordered.last()
        val totalAttempts = ordered.size
        val avgDurationMs = totalDurationMs / totalAttempts

        return UserProgressEntity(
            ownerId = ownerId,
            questionId = questionId,
            subjectId = latest.subjectId,
            topicId = latest.topicId,
            totalAttempts = totalAttempts,
            correctCount = correctCount,
            incorrectCount = incorrectCount,
            lastAttemptedAtEpochMs = latest.answeredAtEpochMs,
            totalDurationMs = totalDurationMs,
            avgDurationMs = avgDurationMs,
            needsRevision = needsRevision,
            consecutiveCorrectRevision = consecutiveCorrectRevision,
            lastCorrect = latest.isCorrect,
            lastIncorrectAtEpochMs = lastIncorrectAtEpochMs,
            masteredAtEpochMs = masteredAtEpochMs,
            isDevelopmentContent = isDevelopmentContent,
        )
    }
}
