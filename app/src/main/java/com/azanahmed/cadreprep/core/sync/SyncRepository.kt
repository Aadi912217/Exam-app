package com.azanahmed.cadreprep.core.sync

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.AccountDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.MockExamDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.dao.ProgressDao
import com.azanahmed.cadreprep.core.database.dao.QuestionDao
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
import com.azanahmed.cadreprep.core.database.entity.SyncStateEntity
import com.azanahmed.cadreprep.core.domain.UserProgressReducer
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.OverallSyncStatus
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PublicationStatus
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.core.model.ReportLocalStatus
import com.azanahmed.cadreprep.core.model.SyncEntityType
import com.azanahmed.cadreprep.core.model.SyncOpStatus
import com.azanahmed.cadreprep.core.model.SyncStatusSummary
import com.azanahmed.cadreprep.core.model.VerificationStatus
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

data class SyncRunSummary(
    val pushedSucceededCount: Int = 0,
    val pushedFailedPermanentCount: Int = 0,
    val pushedRetryableCount: Int = 0,
    val pulledRecordsCount: Int = 0,
    val skippedReason: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SyncRepository(
    private val database: CadrePrepDatabase,
    private val accountDao: AccountDao,
    private val syncDao: SyncDao,
    private val questionDao: QuestionDao,
    private val progressDao: ProgressDao,
    private val practiceDao: PracticeDao,
    private val mockExamDao: MockExamDao,
    private val dailyChallengeDao: DailyChallengeDao,
    private val interactionDao: InteractionDao,
    private val activeOwnerProvider: ActiveOwnerProvider,
    private val remoteSyncGateway: RemoteSyncGateway,
    private val connectivityMonitor: ConnectivityMonitor,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
) {

    private val syncMutex = Mutex()
    private val _isSyncRunning = MutableStateFlow(false)
    private val json = Json { ignoreUnknownKeys = true }

    fun observeActiveSyncStatus(): Flow<SyncStatusSummary> =
        flow {
            activeOwnerProvider.ensureInitialized()
            emit(Unit)
        }.flatMapLatest {
            activeOwnerProvider.activeOwnerId.flatMapLatest { ownerId ->
                combine(
                    accountDao.observeProfile(ownerId),
                    accountDao.observePreferences(ownerId),
                    syncDao.observeSyncState(ownerId),
                    syncDao.observePendingCount(ownerId),
                    syncDao.observeFailedCount(ownerId),
                    connectivityMonitor.isOnline,
                    connectivityMonitor.isWifiConnected,
                    _isSyncRunning,
                ) { values ->
                    val profile = values[0] as? com.azanahmed.cadreprep.core.database.entity.LocalAccountProfileEntity
                    val prefs = values[1] as? AccountPreferenceEntity
                    val syncState = values[2] as? SyncStateEntity
                    val pendingCount = values[3] as Int
                    val failedCount = values[4] as Int
                    val online = values[5] as Boolean
                    val wifi = values[6] as Boolean
                    val running = values[7] as Boolean

                    val isGuest = OwnerScope.isGuest(ownerId) || profile?.isGuest != false
                    val cloudSyncEnabled = prefs?.cloudSyncEnabled ?: true
                    val wifiOnly = prefs?.wifiOnlyDownloads ?: true
                    val overallStatus = when {
                        isGuest -> OverallSyncStatus.LOCAL_ONLY_GUEST
                        !remoteSyncGateway.isAvailable -> OverallSyncStatus.UNCONFIGURED
                        running -> OverallSyncStatus.SYNCING
                        failedCount > 0 -> OverallSyncStatus.ATTENTION_NEEDED
                        !online && pendingCount > 0 -> OverallSyncStatus.OFFLINE_PENDING
                        !cloudSyncEnabled -> OverallSyncStatus.OFFLINE_PENDING
                        pendingCount > 0 -> OverallSyncStatus.OFFLINE_PENDING
                        else -> OverallSyncStatus.UP_TO_DATE
                    }
                    SyncStatusSummary(
                        ownerId = ownerId,
                        isGuest = isGuest,
                        isOnline = online,
                        isWifiConnected = wifi,
                        cloudSyncEnabled = cloudSyncEnabled,
                        wifiOnlyDownloads = wifiOnly,
                        isSyncRunning = running,
                        pendingOpsCount = pendingCount,
                        failedOpsCount = failedCount,
                        lastSuccessfulSyncEpochMs = syncState?.lastSuccessfulSyncEpochMs ?: profile?.lastSyncedEpochMs,
                        lastError = syncState?.lastError,
                        overallStatus = overallStatus,
                    )
                }
            }
        }.flowOn(dispatchers.io)

    suspend fun syncActiveAccount(forceRetryFailed: Boolean = false): Result<SyncRunSummary> =
        withContext(dispatchers.io) {
            syncMutex.withLock {
                val ownerId = activeOwnerProvider.ensureInitialized()
                val uid = OwnerScope.extractFirebaseUid(ownerId)
                    ?: return@withLock Result.success(SyncRunSummary(skippedReason = "Guest workspace is local-only."))

                val prefs = accountDao.getPreferences(ownerId)
                if (prefs?.cloudSyncEnabled == false) {
                    return@withLock Result.success(SyncRunSummary(skippedReason = "Cloud sync is paused in settings."))
                }
                if (!remoteSyncGateway.isAvailable) {
                    return@withLock Result.success(SyncRunSummary(skippedReason = "Cloud backend unavailable."))
                }
                if (!connectivityMonitor.isNetworkConnected()) {
                    return@withLock Result.success(SyncRunSummary(skippedReason = "Offline — queued for later sync."))
                }

                _isSyncRunning.value = true
                val now = clock.nowEpochMs()
                try {
                    val profile = accountDao.getProfile(ownerId)
                    val existingState = syncDao.getSyncState(ownerId) ?: SyncStateEntity(
                        ownerId = ownerId,
                        updatedAtEpochMs = now,
                    )
                    syncDao.upsertSyncState(
                        existingState.copy(
                            lastAttemptSyncEpochMs = now,
                            updatedAtEpochMs = now,
                        ),
                    )

                    if (forceRetryFailed) {
                        syncDao.resetRetryableOpsNow(ownerId, now)
                    }

                    // Ensure remote user profile exists/updated
                    remoteSyncGateway.upsertUserProfile(
                        uid = uid,
                        displayName = profile?.displayName,
                        email = profile?.email,
                        photoUrl = profile?.photoUrl,
                    )

                    var pushedSucceeded = 0
                    var pushedFailedPerm = 0
                    var pushedRetryable = 0

                    while (true) {
                        val dueOps = syncDao.getDueOps(ownerId, clock.nowEpochMs(), limit = PUSH_BATCH_SIZE)
                        if (dueOps.isEmpty()) break

                        val (syncableOps, blockedOps) = dueOps.partition { isOpProductionSafe(it) }
                        if (blockedOps.isNotEmpty()) {
                            blockedOps.forEach { op ->
                                syncDao.upsertPendingOp(
                                    op.copy(
                                        status = SyncOpStatus.FAILED_PERMANENT,
                                        lastError = "Blocked non-production or development item from cloud upload.",
                                        updatedAtEpochMs = clock.nowEpochMs(),
                                    ),
                                )
                            }
                            pushedFailedPerm += blockedOps.size
                        }

                        if (syncableOps.isEmpty()) break

                        syncDao.markOpsStatus(
                            opIds = syncableOps.map { it.opId },
                            status = SyncOpStatus.IN_FLIGHT,
                            updatedAtEpochMs = clock.nowEpochMs(),
                        )

                        val results = remoteSyncGateway.pushSyncOps(uid, syncableOps)
                        val opsById = syncableOps.associateBy { it.opId }
                        val succeededIds = mutableListOf<String>()

                        results.forEach { res ->
                            val op = opsById[res.opId] ?: return@forEach
                            val opNow = clock.nowEpochMs()
                            when (res) {
                                is PushOpResult.Success -> {
                                    succeededIds += op.opId
                                    pushedSucceeded += 1
                                    if (op.entityType == SyncEntityType.QUESTION_REPORT) {
                                        interactionDao.updateReportSyncState(
                                            reportId = op.entityId,
                                            status = ReportLocalStatus.SYNCED,
                                            syncedAtEpochMs = opNow,
                                            remoteDocId = "users/$uid/questionReports/${op.entityId}",
                                            updatedAtEpochMs = opNow,
                                        )
                                    }
                                }

                                is PushOpResult.PermanentFailure -> {
                                    pushedFailedPerm += 1
                                    syncDao.upsertPendingOp(
                                        op.copy(
                                            status = SyncOpStatus.FAILED_PERMANENT,
                                            lastError = res.error,
                                            updatedAtEpochMs = opNow,
                                        ),
                                    )
                                    if (op.entityType == SyncEntityType.QUESTION_REPORT) {
                                        interactionDao.updateReportSyncState(
                                            reportId = op.entityId,
                                            status = ReportLocalStatus.QUEUED_LOCAL,
                                            syncedAtEpochMs = null,
                                            remoteDocId = null,
                                            updatedAtEpochMs = opNow,
                                        )
                                    }
                                }

                                is PushOpResult.RetryableFailure -> {
                                    pushedRetryable += 1
                                    val nextRetryCount = op.retryCount + 1
                                    val backoffMs = minOf(
                                        MAX_RETRY_BACKOFF_MS,
                                        BASE_RETRY_BACKOFF_MS * (1L shl minOf(nextRetryCount - 1, 6)),
                                    )
                                    syncDao.upsertPendingOp(
                                        op.copy(
                                            status = SyncOpStatus.FAILED_RETRYABLE,
                                            retryCount = nextRetryCount,
                                            lastError = res.error,
                                            nextRetryAtEpochMs = opNow + backoffMs,
                                            updatedAtEpochMs = opNow,
                                        ),
                                    )
                                }
                            }
                        }

                        if (succeededIds.isNotEmpty()) {
                            syncDao.deleteOpsByIds(succeededIds)
                        }

                        // Stop loop if everything remaining is deferred for backoff or permanent failure
                        if (dueOps.size < PUSH_BATCH_SIZE || pushedSucceeded == 0) {
                            break
                        }
                    }

                    // Pull remote updates since last cursor
                    val latestSyncState = syncDao.getSyncState(ownerId) ?: existingState
                    val pullResult = remoteSyncGateway.pullUpdatesSince(
                        uid = uid,
                        sinceEpochMs = latestSyncState.lastCursorEpochMs,
                    )

                    if (pullResult.isFailure) {
                        val err = pullResult.exceptionOrNull()?.message ?: "Cloud pull failed."
                        val failNow = clock.nowEpochMs()
                        syncDao.upsertSyncState(
                            latestSyncState.copy(
                                lastError = err,
                                updatedAtEpochMs = failNow,
                            ),
                        )
                        return@withLock Result.failure(
                            pullResult.exceptionOrNull() ?: IllegalStateException(err),
                        )
                    }

                    val snapshot = pullResult.getOrThrow()
                    val pulledCount = reconcilePulledSnapshot(ownerId = ownerId, snapshot = snapshot)

                    val finishedAt = clock.nowEpochMs()
                    val nextCursor = maxOf(latestSyncState.lastCursorEpochMs, snapshot.maxCursorEpochMs)
                    syncDao.upsertSyncState(
                        latestSyncState.copy(
                            lastSuccessfulSyncEpochMs = finishedAt,
                            lastCursorEpochMs = nextCursor,
                            lastError = if (pushedRetryable > 0) "Some queued updates will retry automatically." else null,
                            updatedAtEpochMs = finishedAt,
                        ),
                    )
                    accountDao.updateLastSynced(ownerId, finishedAt)

                    Result.success(
                        SyncRunSummary(
                            pushedSucceededCount = pushedSucceeded,
                            pushedFailedPermanentCount = pushedFailedPerm,
                            pushedRetryableCount = pushedRetryable,
                            pulledRecordsCount = pulledCount,
                        ),
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    val failNow = clock.nowEpochMs()
                    val latest = syncDao.getSyncState(ownerId) ?: SyncStateEntity(ownerId = ownerId)
                    syncDao.upsertSyncState(
                        latest.copy(
                            lastError = e.message ?: "Sync failed unexpectedly.",
                            updatedAtEpochMs = failNow,
                        ),
                    )
                    Result.failure(e)
                } finally {
                    _isSyncRunning.value = false
                }
            }
        }

    private suspend fun reconcilePulledSnapshot(
        ownerId: String,
        snapshot: RemotePullSnapshot,
    ): Int {
        var applied = 0
        database.withTransaction {
            snapshot.preferences?.let { remotePrefs ->
                val local = accountDao.getPreferences(ownerId)
                if (local == null || remotePrefs.updatedAtEpochMs > local.updatedAtEpochMs) {
                    accountDao.upsertPreferences(
                        AccountPreferenceEntity(
                            ownerId = ownerId,
                            onboardingCompleted = remotePrefs.onboardingCompleted,
                            selectedExamIdsCsv = remotePrefs.selectedExamIds.sorted().joinToString(","),
                            dailyQuestionTarget = DailyStudyGoal.sanitize(remotePrefs.dailyQuestionTarget),
                            wifiOnlyDownloads = remotePrefs.wifiOnlyDownloads,
                            cloudSyncEnabled = remotePrefs.cloudSyncEnabled,
                            updatedAtEpochMs = remotePrefs.updatedAtEpochMs,
                            lastSyncedUpdatedAtEpochMs = remotePrefs.updatedAtEpochMs,
                        ),
                    )
                    applied += 1
                }
            }

            snapshot.bookmarks.forEach { remoteBookmark ->
                val questionExists = questionDao.getQuestionWithRelationsById(remoteBookmark.questionId) != null
                if (!questionExists) return@forEach
                val local = interactionDao.getBookmarkEntity(ownerId, remoteBookmark.questionId)
                if (local == null || remoteBookmark.updatedAtEpochMs > local.updatedAtEpochMs) {
                    interactionDao.upsertBookmark(
                        BookmarkEntity(
                            ownerId = ownerId,
                            questionId = remoteBookmark.questionId,
                            createdAtEpochMs = local?.createdAtEpochMs ?: remoteBookmark.createdAtEpochMs,
                            isDeleted = remoteBookmark.isDeleted,
                            updatedAtEpochMs = remoteBookmark.updatedAtEpochMs,
                        ),
                    )
                    applied += 1
                }
            }

            snapshot.practiceSessions.forEach { remoteSession ->
                val local = practiceDao.getSessionEntity(remoteSession.sessionId)
                val mode = enumValues<PracticeMode>().firstOrNull { it.name == remoteSession.practiceMode }
                    ?: PracticeMode.SUBJECT
                val feedback = enumValues<FeedbackMode>().firstOrNull { it.name == remoteSession.feedbackMode }
                    ?: FeedbackMode.IMMEDIATE
                val diffFilter = enumValues<DifficultyFilter>().firstOrNull { it.name == remoteSession.difficultyFilter }
                    ?: DifficultyFilter.MIXED
                val attemptFilter = enumValues<AttemptFilter>().firstOrNull { it.name == remoteSession.attemptFilter }
                    ?: AttemptFilter.ALL
                val status = enumValues<PracticeSessionStatus>().firstOrNull { it.name == remoteSession.status }
                    ?: PracticeSessionStatus.COMPLETED
                if (local == null) {
                    practiceDao.insertSession(
                        PracticeSessionEntity(
                            sessionId = remoteSession.sessionId,
                            practiceMode = mode,
                            feedbackMode = feedback,
                            title = remoteSession.title,
                            filterTopicId = remoteSession.filterTopicId,
                            filterExamId = remoteSession.filterExamId,
                            difficultyFilter = diffFilter,
                            attemptFilter = attemptFilter,
                            currentQuestionIndex = 0,
                            status = status,
                            totalQuestions = remoteSession.totalQuestions,
                            correctCount = remoteSession.correctCount,
                            wrongCount = remoteSession.wrongCount,
                            unansweredCount = remoteSession.unansweredCount,
                            startedAtEpochMs = remoteSession.startedAtEpochMs,
                            completedAtEpochMs = remoteSession.completedAtEpochMs,
                            accumulatedTimeMs = remoteSession.accumulatedTimeMs,
                            lastActiveAtEpochMs = remoteSession.lastActiveAtEpochMs,
                            challengeDateKey = remoteSession.challengeDateKey,
                            ownerId = ownerId,
                            updatedAtEpochMs = remoteSession.updatedAtEpochMs,
                        ),
                    )
                    applied += 1
                } else if (remoteSession.updatedAtEpochMs > local.updatedAtEpochMs &&
                    (status == PracticeSessionStatus.COMPLETED || local.status != PracticeSessionStatus.COMPLETED)
                ) {
                    practiceDao.updateSessionCountsAndProgress(
                        sessionId = local.sessionId,
                        currentIndex = local.currentQuestionIndex,
                        correctCount = remoteSession.correctCount,
                        wrongCount = remoteSession.wrongCount,
                        unansweredCount = remoteSession.unansweredCount,
                        accumulatedTimeMs = maxOf(local.accumulatedTimeMs, remoteSession.accumulatedTimeMs),
                        lastActiveAtEpochMs = remoteSession.lastActiveAtEpochMs,
                    )
                    if (status == PracticeSessionStatus.COMPLETED && local.status != PracticeSessionStatus.COMPLETED) {
                        practiceDao.markSessionCompleted(
                            sessionId = local.sessionId,
                            completedAtEpochMs = remoteSession.completedAtEpochMs ?: remoteSession.lastActiveAtEpochMs,
                            accumulatedTimeMs = maxOf(local.accumulatedTimeMs, remoteSession.accumulatedTimeMs),
                        )
                    }
                    applied += 1
                }
            }

            snapshot.mockAttempts.forEach { remoteMock ->
                if (mockExamDao.getAttemptEntity(remoteMock.attemptId) == null) {
                    val blueprintType = enumValues<MockBlueprintType>()
                        .firstOrNull { it.name == remoteMock.blueprintType } ?: MockBlueprintType.CUSTOM_SIMULATION
                    val verification = enumValues<MockBlueprintVerificationStatus>()
                        .firstOrNull { it.name == remoteMock.verificationStatus } ?: MockBlueprintVerificationStatus.UNVERIFIED
                    val status = enumValues<MockAttemptStatus>()
                        .firstOrNull { it.name == remoteMock.status } ?: MockAttemptStatus.SUBMITTED
                    mockExamDao.insertAttempt(
                        MockExamAttemptEntity(
                            attemptId = remoteMock.attemptId,
                            blueprintId = null, // keep null if blueprint from another pack isn't installed
                            blueprintType = blueprintType,
                            verificationStatus = verification,
                            examId = remoteMock.examId,
                            authorityId = remoteMock.authorityId,
                            titleSnapshot = remoteMock.titleSnapshot,
                            durationSecondsSnapshot = remoteMock.durationSecondsSnapshot,
                            totalQuestionsSnapshot = remoteMock.totalQuestionsSnapshot,
                            positiveMarksSnapshot = remoteMock.positiveMarksSnapshot,
                            negativeMarksSnapshot = remoteMock.negativeMarksSnapshot,
                            unattemptedMarksSnapshot = remoteMock.unattemptedMarksSnapshot,
                            passingPercentageSnapshot = remoteMock.passingPercentageSnapshot,
                            allowPauseExitSnapshot = true,
                            sectionLockedSnapshot = false,
                            authoritativeSourceSummarySnapshot = null,
                            status = status,
                            currentQuestionIndex = 0,
                            startedAtEpochMs = remoteMock.createdAtEpochMs,
                            startedElapsedRealtimeMs = null,
                            startedBootCount = null,
                            deadlineEpochMs = null,
                            lastKnownRemainingMs = 0L,
                            lastUpdatedElapsedRealtimeMs = null,
                            lastUpdatedEpochMs = remoteMock.submittedAtEpochMs ?: remoteMock.updatedAtEpochMs,
                            submittedAtEpochMs = remoteMock.submittedAtEpochMs,
                            timeUsedSeconds = remoteMock.timeUsedSeconds,
                            clockAnomalyDetected = remoteMock.clockAnomalyDetected,
                            clockAnomalyReason = null,
                            isDevelopmentSimulation = false,
                            rawScore = remoteMock.rawScore,
                            maxScore = remoteMock.maxScore,
                            percentageScore = remoteMock.percentageScore,
                            correctCount = remoteMock.correctCount,
                            incorrectCount = remoteMock.incorrectCount,
                            unansweredCount = remoteMock.unansweredCount,
                            createdAtEpochMs = remoteMock.createdAtEpochMs,
                            ownerId = ownerId,
                            updatedAtEpochMs = remoteMock.updatedAtEpochMs,
                        ),
                    )
                    applied += 1
                }
            }

            snapshot.dailyChallenges.forEach { remoteDc ->
                val local = dailyChallengeDao.getChallengeEntity(remoteDc.dateKey, ownerId)
                val status = enumValues<DailyChallengeStatus>()
                    .firstOrNull { it.name == remoteDc.status } ?: DailyChallengeStatus.NOT_STARTED
                if (local == null) {
                    val entity = DailyChallengeEntity(
                        ownerId = ownerId,
                        dateKey = remoteDc.dateKey,
                        challengeId = remoteDc.challengeId,
                        isDevelopmentContent = false,
                        questionCount = remoteDc.questionCount,
                        practiceSessionId = null,
                        status = status,
                        correctCount = remoteDc.correctCount,
                        wrongCount = remoteDc.wrongCount,
                        unansweredCount = remoteDc.unansweredCount,
                        durationMs = remoteDc.durationMs,
                        createdAtEpochMs = remoteDc.createdAtEpochMs,
                        startedAtEpochMs = remoteDc.startedAtEpochMs,
                        completedAtEpochMs = remoteDc.completedAtEpochMs,
                        updatedAtEpochMs = remoteDc.updatedAtEpochMs,
                    )
                    val availableQuestions = remoteDc.questionIds.mapIndexedNotNull { idx, qId ->
                        if (questionDao.getQuestionWithRelationsById(qId) != null) {
                            DailyChallengeQuestionEntity(
                                ownerId = ownerId,
                                dateKey = remoteDc.dateKey,
                                orderIndex = idx,
                                questionId = qId,
                            )
                        } else {
                            null
                        }
                    }
                    dailyChallengeDao.upsertChallengeWithQuestions(entity, availableQuestions)
                    applied += 1
                } else if (remoteDc.updatedAtEpochMs > local.updatedAtEpochMs) {
                    val mergedStatus = if (local.status == DailyChallengeStatus.COMPLETED) {
                        DailyChallengeStatus.COMPLETED
                    } else {
                        status
                    }
                    dailyChallengeDao.updateChallengeStats(
                        dateKey = remoteDc.dateKey,
                        status = mergedStatus,
                        correctCount = maxOf(local.correctCount, remoteDc.correctCount),
                        wrongCount = remoteDc.wrongCount,
                        unansweredCount = remoteDc.unansweredCount,
                        durationMs = maxOf(local.durationMs, remoteDc.durationMs),
                        completedAtEpochMs = remoteDc.completedAtEpochMs ?: local.completedAtEpochMs,
                        updatedAtEpochMs = remoteDc.updatedAtEpochMs,
                        ownerId = ownerId,
                    )
                    applied += 1
                }
            }

            val existingEventIds = progressDao.getAttemptEventsForOwner(ownerId).map { it.eventId }.toSet()
            val affectedQuestionIds = linkedSetOf<String>()
            val newEvents = mutableListOf<QuestionAttemptEventEntity>()

            snapshot.attemptEvents.forEach { remoteEvent ->
                if (remoteEvent.verificationStatusSnapshot != VerificationStatus.VERIFIED.name ||
                    remoteEvent.publicationStatusSnapshot != PublicationStatus.PUBLISHED.name
                ) {
                    return@forEach
                }
                if (remoteEvent.eventId in existingEventIds) return@forEach
                val questionRel = questionDao.getQuestionWithRelationsById(remoteEvent.questionId) ?: return@forEach
                val sourceType = enumValues<AttemptSourceType>()
                    .firstOrNull { it.name == remoteEvent.sourceType } ?: AttemptSourceType.PRACTICE
                val difficulty = enumValues<Difficulty>()
                    .firstOrNull { it.name == remoteEvent.difficulty } ?: questionRel.question.difficulty
                newEvents += QuestionAttemptEventEntity(
                    eventId = remoteEvent.eventId,
                    sourceType = sourceType,
                    sourceId = remoteEvent.sourceId,
                    questionId = remoteEvent.questionId,
                    subjectId = questionRel.question.subjectId,
                    topicId = questionRel.question.topicId,
                    difficulty = difficulty,
                    selectedOptionId = remoteEvent.selectedOptionId,
                    isCorrect = remoteEvent.isCorrect,
                    answeringDurationMs = remoteEvent.answeringDurationMs,
                    answeredAtEpochMs = remoteEvent.answeredAtEpochMs,
                    karachiDateKey = remoteEvent.karachiDateKey,
                    isMistakeRevision = remoteEvent.isMistakeRevision,
                    isDevelopmentContent = false,
                    verificationStatusSnapshot = VerificationStatus.VERIFIED,
                    publicationStatusSnapshot = PublicationStatus.PUBLISHED,
                    ownerId = ownerId,
                    contentVersion = remoteEvent.contentVersion,
                    updatedAtEpochMs = remoteEvent.updatedAtEpochMs,
                )
                affectedQuestionIds += remoteEvent.questionId
            }

            if (newEvents.isNotEmpty()) {
                progressDao.upsertAttemptEvents(newEvents)
                applied += newEvents.size
                affectedQuestionIds.forEach { qId ->
                    val eventsForQuestion = progressDao.getEventsForQuestion(qId, ownerId)
                    val reduced = UserProgressReducer.reduce(qId, eventsForQuestion, ownerId)
                    if (reduced != null) {
                        progressDao.upsertUserProgress(reduced)
                    }
                }
            }

            snapshot.questionReports.forEach { remoteReport ->
                if (interactionDao.getReportById(remoteReport.reportId) == null &&
                    questionDao.getQuestionWithRelationsById(remoteReport.questionId) != null
                ) {
                    val reason = enumValues<QuestionReportReason>()
                        .firstOrNull { it.name == remoteReport.reportType } ?: QuestionReportReason.OTHER
                    interactionDao.upsertReport(
                        QuestionReportEntity(
                            reportId = remoteReport.reportId,
                            questionId = remoteReport.questionId,
                            contentVersion = remoteReport.contentVersion,
                            reportType = reason,
                            details = remoteReport.details,
                            createdAtEpochMs = remoteReport.createdAtEpochMs,
                            localStatus = ReportLocalStatus.SYNCED,
                            ownerId = ownerId,
                            syncedAtEpochMs = remoteReport.updatedAtEpochMs,
                            remoteDocId = remoteReport.reportId,
                            updatedAtEpochMs = remoteReport.updatedAtEpochMs,
                        ),
                    )
                    applied += 1
                }
            }
        }
        return applied
    }

    private fun isOpProductionSafe(op: PendingSyncOpEntity): Boolean {
        if (OwnerScope.isGuest(op.ownerId)) return false
        return when (op.entityType) {
            SyncEntityType.ATTEMPT_EVENT -> runCatching {
                val p = json.decodeFromString<SyncAttemptEventPayload>(op.payloadJson)
                p.verificationStatusSnapshot == VerificationStatus.VERIFIED.name &&
                    p.publicationStatusSnapshot == PublicationStatus.PUBLISHED.name
            }.getOrDefault(false)

            else -> true
        }
    }

    companion object {
        private const val PUSH_BATCH_SIZE = 400
        private const val BASE_RETRY_BACKOFF_MS = 30_000L
        private const val MAX_RETRY_BACKOFF_MS = 1_800_000L
    }
}
