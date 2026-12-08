package com.azanahmed.cadreprep.core.sync

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.database.dao.SyncDao
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.BookmarkEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.entity.PendingSyncOpEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import com.azanahmed.cadreprep.core.model.SyncOperationType
import com.azanahmed.cadreprep.core.model.VerificationStatus
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class SyncPreferencePayload(
    val onboardingCompleted: Boolean,
    val selectedExamIds: List<String>,
    val dailyQuestionTarget: Int,
    val wifiOnlyDownloads: Boolean,
    val cloudSyncEnabled: Boolean,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncBookmarkPayload(
    val questionId: String,
    val createdAtEpochMs: Long,
    val isDeleted: Boolean,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncAttemptEventPayload(
    val eventId: String,
    val sourceType: String,
    val sourceId: String,
    val questionId: String,
    val subjectId: String,
    val topicId: String,
    val difficulty: String,
    val selectedOptionId: String,
    val isCorrect: Boolean,
    val answeringDurationMs: Long,
    val answeredAtEpochMs: Long,
    val karachiDateKey: String,
    val isMistakeRevision: Boolean,
    val contentVersion: Int,
    val verificationStatusSnapshot: String,
    val publicationStatusSnapshot: String,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncPracticeSessionPayload(
    val sessionId: String,
    val practiceMode: String,
    val feedbackMode: String,
    val title: String,
    val filterTopicId: String?,
    val filterExamId: String?,
    val difficultyFilter: String,
    val attemptFilter: String,
    val status: String,
    val totalQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val startedAtEpochMs: Long,
    val completedAtEpochMs: Long?,
    val accumulatedTimeMs: Long,
    val lastActiveAtEpochMs: Long,
    val challengeDateKey: String?,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncMockAttemptPayload(
    val attemptId: String,
    val blueprintId: String?,
    val blueprintType: String,
    val verificationStatus: String,
    val examId: String?,
    val authorityId: String?,
    val titleSnapshot: String,
    val durationSecondsSnapshot: Int,
    val totalQuestionsSnapshot: Int,
    val positiveMarksSnapshot: String,
    val negativeMarksSnapshot: String,
    val unattemptedMarksSnapshot: String,
    val passingPercentageSnapshot: String?,
    val status: String,
    val submittedAtEpochMs: Long?,
    val timeUsedSeconds: Int,
    val clockAnomalyDetected: Boolean,
    val rawScore: String?,
    val maxScore: String?,
    val percentageScore: String?,
    val correctCount: Int,
    val incorrectCount: Int,
    val unansweredCount: Int,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncDailyChallengePayload(
    val dateKey: String,
    val challengeId: String,
    val questionCount: Int,
    val status: String,
    val correctCount: Int,
    val wrongCount: Int,
    val unansweredCount: Int,
    val durationMs: Long,
    val createdAtEpochMs: Long,
    val startedAtEpochMs: Long?,
    val completedAtEpochMs: Long?,
    val questionIds: List<String>,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncQuestionReportPayload(
    val reportId: String,
    val questionId: String,
    val contentVersion: Int,
    val reportType: String,
    val details: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
)

@Serializable
data class SyncPackStatePayload(
    val packId: String,
    val installedVersion: Int,
    val installState: String,
    val updatedAtEpochMs: Long,
)

interface SyncOutboxWriter {
    suspend fun enqueuePreferences(ownerId: String, entity: AccountPreferenceEntity)

    suspend fun enqueueBookmark(ownerId: String, entity: BookmarkEntity, isProductionApproved: Boolean)

    suspend fun enqueueAttemptEvent(ownerId: String, entity: QuestionAttemptEventEntity)

    suspend fun enqueueAttemptEvents(ownerId: String, entities: List<QuestionAttemptEventEntity>)

    suspend fun enqueuePracticeSession(
        ownerId: String,
        entity: PracticeSessionEntity,
        containsNonProductionQuestions: Boolean,
    )

    suspend fun enqueueMockAttempt(ownerId: String, entity: MockExamAttemptEntity)

    suspend fun enqueueDailyChallenge(
        ownerId: String,
        challenge: DailyChallengeEntity,
        questions: List<DailyChallengeQuestionEntity>,
    )

    suspend fun enqueueQuestionReport(
        ownerId: String,
        entity: QuestionReportEntity,
        isProductionApproved: Boolean,
    )

    suspend fun enqueuePackState(
        ownerId: String,
        packId: String,
        installedVersion: Int,
        installState: String,
    )
}

class RoomSyncOutboxWriter(
    private val syncDao: SyncDao,
    private val clock: AppClock,
    private val onEnqueued: ((String) -> Unit)? = null,
) : SyncOutboxWriter {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    override suspend fun enqueuePreferences(ownerId: String, entity: AccountPreferenceEntity) {
        if (OwnerScope.isGuest(ownerId)) return
        val payload = SyncPreferencePayload(
            onboardingCompleted = entity.onboardingCompleted,
            selectedExamIds = entity.selectedExamIdsCsv.split(',').filter { it.isNotBlank() }.sorted(),
            dailyQuestionTarget = entity.dailyQuestionTarget,
            wifiOnlyDownloads = entity.wifiOnlyDownloads,
            cloudSyncEnabled = entity.cloudSyncEnabled,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.ACCOUNT_PREFERENCES,
            entityId = "preferences",
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueueBookmark(
        ownerId: String,
        entity: BookmarkEntity,
        isProductionApproved: Boolean,
    ) {
        if (OwnerScope.isGuest(ownerId) || !isProductionApproved) return
        val payload = SyncBookmarkPayload(
            questionId = entity.questionId,
            createdAtEpochMs = entity.createdAtEpochMs,
            isDeleted = entity.isDeleted,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.BOOKMARK,
            entityId = entity.questionId,
            operationType = if (entity.isDeleted) SyncOperationType.DELETE else SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueueAttemptEvent(ownerId: String, entity: QuestionAttemptEventEntity) {
        enqueueAttemptEvents(ownerId, listOf(entity))
    }

    override suspend fun enqueueAttemptEvents(
        ownerId: String,
        entities: List<QuestionAttemptEventEntity>,
    ) {
        if (OwnerScope.isGuest(ownerId) || entities.isEmpty()) return
        val syncable = entities.filter { isAttemptEventSyncable(it) }
        if (syncable.isEmpty()) return
        val now = clock.nowEpochMs()
        val ops = syncable.map { entity ->
            val payload = SyncAttemptEventPayload(
                eventId = entity.eventId,
                sourceType = entity.sourceType.name,
                sourceId = entity.sourceId,
                questionId = entity.questionId,
                subjectId = entity.subjectId,
                topicId = entity.topicId,
                difficulty = entity.difficulty.name,
                selectedOptionId = entity.selectedOptionId,
                isCorrect = entity.isCorrect,
                answeringDurationMs = entity.answeringDurationMs,
                answeredAtEpochMs = entity.answeredAtEpochMs,
                karachiDateKey = entity.karachiDateKey,
                isMistakeRevision = entity.isMistakeRevision,
                contentVersion = entity.contentVersion,
                verificationStatusSnapshot = entity.verificationStatusSnapshot.name,
                publicationStatusSnapshot = entity.publicationStatusSnapshot.name,
                updatedAtEpochMs = entity.updatedAtEpochMs,
            )
            buildOp(
                ownerId = ownerId,
                entityType = SyncEntityType.ATTEMPT_EVENT,
                entityId = entity.eventId,
                operationType = SyncOperationType.UPSERT,
                payloadJson = json.encodeToString(payload),
                now = now,
            )
        }
        syncDao.upsertPendingOps(ops)
        onEnqueued?.invoke(ownerId)
    }

    override suspend fun enqueuePracticeSession(
        ownerId: String,
        entity: PracticeSessionEntity,
        containsNonProductionQuestions: Boolean,
    ) {
        if (OwnerScope.isGuest(ownerId) || containsNonProductionQuestions) return
        val payload = SyncPracticeSessionPayload(
            sessionId = entity.sessionId,
            practiceMode = entity.practiceMode.name,
            feedbackMode = entity.feedbackMode.name,
            title = entity.title,
            filterTopicId = entity.filterTopicId,
            filterExamId = entity.filterExamId,
            difficultyFilter = entity.difficultyFilter.name,
            attemptFilter = entity.attemptFilter.name,
            status = entity.status.name,
            totalQuestions = entity.totalQuestions,
            correctCount = entity.correctCount,
            wrongCount = entity.wrongCount,
            unansweredCount = entity.unansweredCount,
            startedAtEpochMs = entity.startedAtEpochMs,
            completedAtEpochMs = entity.completedAtEpochMs,
            accumulatedTimeMs = entity.accumulatedTimeMs,
            lastActiveAtEpochMs = entity.lastActiveAtEpochMs,
            challengeDateKey = entity.challengeDateKey,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.PRACTICE_SESSION,
            entityId = entity.sessionId,
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueueMockAttempt(ownerId: String, entity: MockExamAttemptEntity) {
        if (OwnerScope.isGuest(ownerId) || entity.isDevelopmentSimulation) return
        if (!entity.status.isSubmitted) return
        val payload = SyncMockAttemptPayload(
            attemptId = entity.attemptId,
            blueprintId = entity.blueprintId,
            blueprintType = entity.blueprintType.name,
            verificationStatus = entity.verificationStatus.name,
            examId = entity.examId,
            authorityId = entity.authorityId,
            titleSnapshot = entity.titleSnapshot,
            durationSecondsSnapshot = entity.durationSecondsSnapshot,
            totalQuestionsSnapshot = entity.totalQuestionsSnapshot,
            positiveMarksSnapshot = entity.positiveMarksSnapshot,
            negativeMarksSnapshot = entity.negativeMarksSnapshot,
            unattemptedMarksSnapshot = entity.unattemptedMarksSnapshot,
            passingPercentageSnapshot = entity.passingPercentageSnapshot,
            status = entity.status.name,
            submittedAtEpochMs = entity.submittedAtEpochMs,
            timeUsedSeconds = entity.timeUsedSeconds,
            clockAnomalyDetected = entity.clockAnomalyDetected,
            rawScore = entity.rawScore,
            maxScore = entity.maxScore,
            percentageScore = entity.percentageScore,
            correctCount = entity.correctCount,
            incorrectCount = entity.incorrectCount,
            unansweredCount = entity.unansweredCount,
            createdAtEpochMs = entity.createdAtEpochMs,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.MOCK_ATTEMPT,
            entityId = entity.attemptId,
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueueDailyChallenge(
        ownerId: String,
        challenge: DailyChallengeEntity,
        questions: List<DailyChallengeQuestionEntity>,
    ) {
        if (OwnerScope.isGuest(ownerId) || challenge.isDevelopmentContent) return
        val payload = SyncDailyChallengePayload(
            dateKey = challenge.dateKey,
            challengeId = challenge.challengeId,
            questionCount = challenge.questionCount,
            status = challenge.status.name,
            correctCount = challenge.correctCount,
            wrongCount = challenge.wrongCount,
            unansweredCount = challenge.unansweredCount,
            durationMs = challenge.durationMs,
            createdAtEpochMs = challenge.createdAtEpochMs,
            startedAtEpochMs = challenge.startedAtEpochMs,
            completedAtEpochMs = challenge.completedAtEpochMs,
            questionIds = questions.sortedBy { it.orderIndex }.map { it.questionId },
            updatedAtEpochMs = challenge.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.DAILY_CHALLENGE,
            entityId = challenge.dateKey,
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueueQuestionReport(
        ownerId: String,
        entity: QuestionReportEntity,
        isProductionApproved: Boolean,
    ) {
        if (OwnerScope.isGuest(ownerId) || !isProductionApproved) return
        val payload = SyncQuestionReportPayload(
            reportId = entity.reportId,
            questionId = entity.questionId,
            contentVersion = entity.contentVersion,
            reportType = entity.reportType.name,
            details = entity.details,
            createdAtEpochMs = entity.createdAtEpochMs,
            updatedAtEpochMs = entity.updatedAtEpochMs,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.QUESTION_REPORT,
            entityId = entity.reportId,
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    override suspend fun enqueuePackState(
        ownerId: String,
        packId: String,
        installedVersion: Int,
        installState: String,
    ) {
        if (OwnerScope.isGuest(ownerId)) return
        val now = clock.nowEpochMs()
        val payload = SyncPackStatePayload(
            packId = packId,
            installedVersion = installedVersion,
            installState = installState,
            updatedAtEpochMs = now,
        )
        upsertSingle(
            ownerId = ownerId,
            entityType = SyncEntityType.CONTENT_PACK_STATE,
            entityId = packId,
            operationType = SyncOperationType.UPSERT,
            payloadJson = json.encodeToString(payload),
        )
    }

    private suspend fun upsertSingle(
        ownerId: String,
        entityType: SyncEntityType,
        entityId: String,
        operationType: SyncOperationType,
        payloadJson: String,
    ) {
        val now = clock.nowEpochMs()
        syncDao.upsertPendingOp(
            buildOp(
                ownerId = ownerId,
                entityType = entityType,
                entityId = entityId,
                operationType = operationType,
                payloadJson = payloadJson,
                now = now,
            ),
        )
        onEnqueued?.invoke(ownerId)
    }

    private fun buildOp(
        ownerId: String,
        entityType: SyncEntityType,
        entityId: String,
        operationType: SyncOperationType,
        payloadJson: String,
        now: Long,
    ): PendingSyncOpEntity {
        val opId = "${ownerId}:${entityType.name}:$entityId"
        return PendingSyncOpEntity(
            opId = opId,
            ownerId = ownerId,
            entityType = entityType,
            entityId = entityId,
            operationType = operationType,
            payloadJson = payloadJson,
            idempotencyKey = "$opId:$now",
            status = SyncOpStatus.PENDING,
            retryCount = 0,
            lastError = null,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            nextRetryAtEpochMs = 0L,
        )
    }

    companion object {
        fun isAttemptEventSyncable(entity: QuestionAttemptEventEntity): Boolean =
            !entity.isDevelopmentContent &&
                entity.verificationStatusSnapshot == VerificationStatus.VERIFIED &&
                entity.publicationStatusSnapshot == PublicationStatus.PUBLISHED
    }
}
