package com.azanahmed.cadreprep.feature.account.domain

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.MockExamDao
import com.azanahmed.cadreprep.core.database.dao.OwnerDataDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.dao.ProgressDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
import com.azanahmed.cadreprep.core.database.dao.SyncDao
import com.azanahmed.cadreprep.core.database.entity.AccountPreferenceEntity
import com.azanahmed.cadreprep.core.database.entity.BookmarkEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionAttemptEventEntity
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.domain.UserProgressReducer
import com.azanahmed.cadreprep.core.model.AccountMergeReport
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.GuestDataSummary
import com.azanahmed.cadreprep.core.model.MergeStatus
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import kotlinx.coroutines.withContext

class AccountMergeUseCase(
    private val database: CadrePrepDatabase,
    private val accountDao: AccountDao,
    private val syncDao: SyncDao,
    private val ownerDataDao: OwnerDataDao,
    private val practiceDao: PracticeDao,
    private val mockExamDao: MockExamDao,
    private val progressDao: ProgressDao,
    private val interactionDao: InteractionDao,
    private val dailyChallengeDao: DailyChallengeDao,
    private val questionDao: QuestionDao,
    private val syncOutboxWriter: SyncOutboxWriter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    suspend fun inspectGuestData(): GuestDataSummary = withContext(dispatchers.io) {
        val guestId = OwnerScope.GUEST_OWNER_ID
        GuestDataSummary(
            practiceSessionCount = ownerDataDao.countPracticeSessions(guestId),
            mockAttemptCount = ownerDataDao.countMockAttempts(guestId),
            attemptEventCount = ownerDataDao.countSyncableAttemptEvents(guestId),
            bookmarkCount = ownerDataDao.countBookmarks(guestId),
            dailyChallengeCount = ownerDataDao.countSyncableDailyChallenges(guestId),
            reportCount = ownerDataDao.countReports(guestId),
            devExcludedCount = ownerDataDao.countDevAttemptEvents(guestId),
        )
    }

    suspend fun mergeGuestIntoAccount(targetOwnerId: String): Result<AccountMergeReport> =
        withContext(dispatchers.io) {
            if (OwnerScope.isGuest(targetOwnerId)) {
                return@withContext Result.failure(IllegalArgumentException("Target owner cannot be guest."))
            }
            val guestId = OwnerScope.GUEST_OWNER_ID
            try {
                val report = database.withTransaction {
                    val now = clock.nowEpochMs()
                    val existingState = syncDao.getSyncState(targetOwnerId)
                    if (existingState?.mergeStatus == MergeStatus.COMPLETED &&
                        existingState.mergeSourceGuestId == guestId &&
                        !inspectGuestDataInTx().hasAnyGuestData
                    ) {
                        return@withTransaction AccountMergeReport(
                            targetOwnerId = targetOwnerId,
                            mergedSessionsCount = 0,
                            mergedMockAttemptsCount = 0,
                            mergedAttemptEventsCount = 0,
                            mergedBookmarksCount = 0,
                            mergedDailyChallengesCount = 0,
                            mergedReportsCount = 0,
                            skippedDevItemsCount = 0,
                            alreadyCompleted = true,
                        )
                    }

                    syncDao.upsertSyncState(
                        (existingState ?: SyncStateEntity(ownerId = targetOwnerId)).copy(
                            mergeStatus = MergeStatus.IN_PROGRESS,
                            mergeSourceGuestId = guestId,
                            updatedAtEpochMs = now,
                        ),
                    )

                    var skippedDev = 0

                    // 1. Preferences merge (preserve onboarding & target settings if guest is newer/configured)
                    val guestPrefs = accountDao.getPreferences(guestId)
                    val targetPrefs = accountDao.getPreferences(targetOwnerId)
                    if (guestPrefs != null &&
                        (targetPrefs == null || (!targetPrefs.onboardingCompleted && guestPrefs.onboardingCompleted) ||
                            guestPrefs.updatedAtEpochMs > targetPrefs.updatedAtEpochMs)
                    ) {
                        val mergedPrefs = AccountPreferenceEntity(
                            ownerId = targetOwnerId,
                            onboardingCompleted = guestPrefs.onboardingCompleted || (targetPrefs?.onboardingCompleted == true),
                            selectedExamIdsCsv = guestPrefs.selectedExamIdsCsv.ifBlank { targetPrefs?.selectedExamIdsCsv.orEmpty() },
                            dailyQuestionTarget = guestPrefs.dailyQuestionTarget,
                            wifiOnlyDownloads = guestPrefs.wifiOnlyDownloads,
                            cloudSyncEnabled = targetPrefs?.cloudSyncEnabled ?: guestPrefs.cloudSyncEnabled,
                            updatedAtEpochMs = now,
                        )
                        accountDao.upsertPreferences(mergedPrefs)
                        syncOutboxWriter.enqueuePreferences(targetOwnerId, mergedPrefs)
                    }

                    // 2. Practice sessions
                    val guestSessions = practiceDao.getAllSessionsForOwner(guestId)
                    val sessionDevFlags = guestSessions.associate { session ->
                        session.sessionId to practiceDao.sessionContainsNonProductionQuestions(session.sessionId)
                    }
                    ownerDataDao.reassignPracticeSessions(
                        sourceOwnerId = guestId,
                        targetOwnerId = targetOwnerId,
                        nowEpochMs = now,
                    )
                    guestSessions.forEach { session ->
                        val hasNonProd = sessionDevFlags[session.sessionId] ?: true
                        if (hasNonProd) {
                            skippedDev += 1
                        } else {
                            syncOutboxWriter.enqueuePracticeSession(
                                ownerId = targetOwnerId,
                                entity = session.copy(ownerId = targetOwnerId, updatedAtEpochMs = now),
                                containsNonProductionQuestions = false,
                            )
                        }
                    }

                    // 3. Mock attempts
                    val guestMocks = mockExamDao.getAllAttemptsForOwner(guestId)
                    ownerDataDao.reassignMockAttempts(
                        sourceOwnerId = guestId,
                        targetOwnerId = targetOwnerId,
                        nowEpochMs = now,
                    )
                    guestMocks.forEach { attempt ->
                        if (attempt.isDevelopmentSimulation) {
                            skippedDev += 1
                        } else if (attempt.status.isSubmitted) {
                            syncOutboxWriter.enqueueMockAttempt(
                                ownerId = targetOwnerId,
                                entity = attempt.copy(ownerId = targetOwnerId, updatedAtEpochMs = now),
                            )
                        }
                    }

                    // 4. Bookmarks (LWW by updatedAtEpochMs)
                    val guestBookmarks = interactionDao.getAllBookmarksIncludingDeleted(guestId)
                    var mergedBookmarks = 0
                    guestBookmarks.forEach { gb ->
                        val existingTarget = interactionDao.getBookmarkEntity(targetOwnerId, gb.questionId)
                        val resolved = if (existingTarget == null || gb.updatedAtEpochMs >= existingTarget.updatedAtEpochMs) {
                            BookmarkEntity(
                                ownerId = targetOwnerId,
                                questionId = gb.questionId,
                                createdAtEpochMs = existingTarget?.createdAtEpochMs ?: gb.createdAtEpochMs,
                                isDeleted = gb.isDeleted,
                                updatedAtEpochMs = gb.updatedAtEpochMs,
                            )
                        } else {
                            existingTarget
                        }
                        interactionDao.upsertBookmark(resolved)
                        val question = questionDao.getQuestionWithRelationsById(gb.questionId)?.question
                        val isProd = question != null &&
                            question.verificationStatus == VerificationStatus.VERIFIED &&
                            question.publicationStatus == PublicationStatus.PUBLISHED
                        if (isProd) {
                            syncOutboxWriter.enqueueBookmark(targetOwnerId, resolved, isProductionApproved = true)
                        } else {
                            skippedDev += 1
                        }
                        mergedBookmarks += 1
                    }
                    ownerDataDao.deleteBookmarksForOwner(guestId)

                    // 5. Daily challenges
                    val guestChallenges = dailyChallengeDao.getAllChallenges(guestId)
                    var mergedChallenges = 0
                    guestChallenges.forEach { gc ->
                        val guestQuestions = dailyChallengeDao.getChallengeQuestionEntities(gc.dateKey, guestId)
                        val targetExisting = dailyChallengeDao.getChallengeEntity(gc.dateKey, targetOwnerId)
                        val pickGuest = targetExisting == null ||
                            (gc.status == DailyChallengeStatus.COMPLETED && targetExisting.status != DailyChallengeStatus.COMPLETED) ||
                            (gc.status == targetExisting.status && gc.updatedAtEpochMs > targetExisting.updatedAtEpochMs)

                        if (pickGuest) {
                            val migratedChallenge = gc.copy(ownerId = targetOwnerId, updatedAtEpochMs = now)
                            val migratedQuestions = guestQuestions.map {
                                DailyChallengeQuestionEntity(
                                    ownerId = targetOwnerId,
                                    dateKey = it.dateKey,
                                    orderIndex = it.orderIndex,
                                    questionId = it.questionId,
                                )
                            }
                            dailyChallengeDao.upsertChallengeWithQuestions(migratedChallenge, migratedQuestions)
                            if (migratedChallenge.isDevelopmentContent) {
                                skippedDev += 1
                            } else {
                                syncOutboxWriter.enqueueDailyChallenge(targetOwnerId, migratedChallenge, migratedQuestions)
                            }
                            mergedChallenges += 1
                        } else {
                            mergedChallenges += 1
                        }
                    }
                    ownerDataDao.deleteDailyChallengeQuestionsForOwner(guestId)
                    ownerDataDao.deleteDailyChallengesForOwner(guestId)

                    // 6. Attempt events & deterministic UserProgress rebuild
                    val guestEvents = progressDao.getAttemptEventsForOwner(guestId)
                    val targetExistingKeys = progressDao.getAttemptEventsForOwner(targetOwnerId)
                        .map { "${it.sourceType.name}:${it.sourceId}:${it.questionId}" }
                        .toHashSet()
                    val affectedQuestionIds = linkedSetOf<String>()
                    val targetNewEvents = mutableListOf<QuestionAttemptEventEntity>()
                    val syncableNewEvents = mutableListOf<QuestionAttemptEventEntity>()

                    guestEvents.forEach { ge ->
                        val sourceKey = "${ge.sourceType.name}:${ge.sourceId}:${ge.questionId}"
                        if (sourceKey in targetExistingKeys) return@forEach
                        val newEvent = ge.copy(
                            eventId = UserProgressReducer.makeEventId(
                                sourceType = ge.sourceType,
                                sourceId = ge.sourceId,
                                questionId = ge.questionId,
                                ownerId = targetOwnerId,
                            ),
                            ownerId = targetOwnerId,
                            updatedAtEpochMs = now,
                        )
                        targetNewEvents += newEvent
                        affectedQuestionIds += ge.questionId
                        if (newEvent.isDevelopmentContent ||
                            newEvent.verificationStatusSnapshot != VerificationStatus.VERIFIED ||
                            newEvent.publicationStatusSnapshot != PublicationStatus.PUBLISHED
                        ) {
                            skippedDev += 1
                        } else {
                            syncableNewEvents += newEvent
                        }
                    }

                    if (targetNewEvents.isNotEmpty()) {
                        progressDao.upsertAttemptEvents(targetNewEvents)
                    }
                    ownerDataDao.deleteUserProgressForOwner(guestId)
                    ownerDataDao.deleteAttemptEventsForOwner(guestId)

                    affectedQuestionIds.forEach { questionId ->
                        val allTargetEvents = progressDao.getEventsForQuestion(questionId, targetOwnerId)
                        val reduced = UserProgressReducer.reduce(questionId, allTargetEvents, targetOwnerId)
                        if (reduced != null) {
                            progressDao.upsertUserProgress(reduced)
                        }
                    }
                    if (syncableNewEvents.isNotEmpty()) {
                        syncOutboxWriter.enqueueAttemptEvents(targetOwnerId, syncableNewEvents)
                    }

                    // 7. Question reports
                    val guestReports = interactionDao.getReportsForOwner(guestId)
                    guestReports.forEach { report ->
                        val migrated = report.copy(ownerId = targetOwnerId, updatedAtEpochMs = now)
                        interactionDao.reassignReportOwner(report.reportId, targetOwnerId, now)
                        val question = questionDao.getQuestionWithRelationsById(report.questionId)?.question
                        val isProd = question != null &&
                            question.verificationStatus == VerificationStatus.VERIFIED &&
                            question.publicationStatus == PublicationStatus.PUBLISHED
                        if (isProd) {
                            syncOutboxWriter.enqueueQuestionReport(targetOwnerId, migrated, isProductionApproved = true)
                        } else {
                            skippedDev += 1
                        }
                    }

                    // Clear guest account preferences so guest resets cleanly if user signs out later
                    accountDao.deletePreferences(guestId)

                    // Reassign local-only AI saved learning artifacts and AI output reports (never synced to cloud)
                    ownerDataDao.reassignAiArtifacts(
                        sourceOwnerId = guestId,
                        targetOwnerId = targetOwnerId,
                        nowEpochMs = now,
                    )
                    ownerDataDao.reassignAiOutputReports(
                        sourceOwnerId = guestId,
                        targetOwnerId = targetOwnerId,
                        nowEpochMs = now,
                    )

                    val finalState = syncDao.getSyncState(targetOwnerId) ?: SyncStateEntity(ownerId = targetOwnerId)
                    syncDao.upsertSyncState(
                        finalState.copy(
                            mergeStatus = MergeStatus.COMPLETED,
                            mergeSourceGuestId = guestId,
                            updatedAtEpochMs = now,
                        ),
                    )

                    AccountMergeReport(
                        targetOwnerId = targetOwnerId,
                        mergedSessionsCount = guestSessions.size,
                        mergedMockAttemptsCount = guestMocks.size,
                        mergedAttemptEventsCount = targetNewEvents.size,
                        mergedBookmarksCount = mergedBookmarks,
                        mergedDailyChallengesCount = mergedChallenges,
                        mergedReportsCount = guestReports.size,
                        skippedDevItemsCount = skippedDev,
                        alreadyCompleted = false,
                    )
                }
                Result.success(report)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private suspend fun inspectGuestDataInTx(): GuestDataSummary {
        val guestId = OwnerScope.GUEST_OWNER_ID
        return GuestDataSummary(
            practiceSessionCount = ownerDataDao.countPracticeSessions(guestId),
            mockAttemptCount = ownerDataDao.countMockAttempts(guestId),
            attemptEventCount = ownerDataDao.countSyncableAttemptEvents(guestId),
            bookmarkCount = ownerDataDao.countBookmarks(guestId),
            dailyChallengeCount = ownerDataDao.countSyncableDailyChallenges(guestId),
            reportCount = ownerDataDao.countReports(guestId),
            devExcludedCount = ownerDataDao.countDevAttemptEvents(guestId),
        )
    }
}
