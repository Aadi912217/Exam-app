package com.azanahmed.cadreprep.feature.dailychallenge.data

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.DailyChallengeWithQuestions
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.feature.dailychallenge.domain.CalculateStreakUseCase
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeGenerationResult
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeQuestionCandidate
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeStartOutcome
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSubjectMix
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSummary
import com.azanahmed.cadreprep.feature.dailychallenge.domain.GenerateDailyChallengeUseCase
import com.azanahmed.cadreprep.feature.dailychallenge.domain.StreakSummary
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

interface DailyChallengeRepository {
    fun observeTodayChallenge(): Flow<DailyChallengeSummary>

    fun observeStreakSummary(): Flow<StreakSummary>

    fun observeChallengeHistory(limit: Int = 30): Flow<List<DailyChallengeSummary>>

    suspend fun ensureTodayChallenge(): DailyChallengeSummary

    suspend fun startOrResumeTodayChallenge(): Result<DailyChallengeStartOutcome>
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomDailyChallengeRepository(
    private val database: CadrePrepDatabase,
    private val dailyChallengeDao: DailyChallengeDao,
    private val practiceDao: PracticeDao,
    private val catalogDao: CatalogDao,
    private val questionRepository: QuestionRepository,
    private val seedImporter: SeedImporter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val generateDailyChallengeUseCase: GenerateDailyChallengeUseCase = GenerateDailyChallengeUseCase(),
    private val calculateStreakUseCase: CalculateStreakUseCase = CalculateStreakUseCase(),
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
) : DailyChallengeRepository {

    private val onlyVerifiedPublished: Boolean
        get() = !questionRepository.isDebugContentAllowed

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeTodayChallenge(): Flow<DailyChallengeSummary> = flow {
        val nowEpochMs = clock.nowEpochMs()
        val todayKey = KarachiTime.dateKeyForEpochMs(nowEpochMs)
        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                flow {
                    val initial = ensureTodayChallengeForOwner(ownerId)
                    emit(initial)
                    emitAll(
                        dailyChallengeDao.observeChallengeWithQuestions(todayKey, ownerId)
                            .map { withQuestions ->
                                if (withQuestions == null ||
                                    (onlyVerifiedPublished && withQuestions.challenge.isDevelopmentContent)
                                ) {
                                    buildUnavailableSummary(todayKey)
                                } else {
                                    withQuestions.toSummary()
                                }
                            },
                    )
                }
            },
        )
    }.flowOn(dispatchers.io)

    override fun observeStreakSummary(): Flow<StreakSummary> = flow {
        seedImporter.ensureSeeded()
        val nowEpochMs = clock.nowEpochMs()
        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                dailyChallengeDao.observeCompletedDateKeys(onlyVerifiedPublished, ownerId)
                    .map { completedDateKeys ->
                        calculateStreakUseCase(
                            completedDateKeys = completedDateKeys,
                            nowEpochMs = nowEpochMs,
                        )
                    }
            },
        )
    }.flowOn(dispatchers.io)

    override fun observeChallengeHistory(limit: Int): Flow<List<DailyChallengeSummary>> = flow {
        seedImporter.ensureSeeded()
        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                dailyChallengeDao.observeAllChallenges(ownerId)
                    .map { list ->
                        list
                            .filter { !onlyVerifiedPublished || !it.isDevelopmentContent }
                            .take(limit)
                            .map { entity ->
                                DailyChallengeSummary(
                                    dateKey = entity.dateKey,
                                    challengeId = entity.challengeId,
                                    isAvailable = true,
                                    eligibleQuestionCount = entity.questionCount,
                                    questionCount = entity.questionCount,
                                    status = entity.status,
                                    practiceSessionId = entity.practiceSessionId,
                                    correctCount = entity.correctCount,
                                    wrongCount = entity.wrongCount,
                                    unansweredCount = entity.unansweredCount,
                                    durationMs = entity.durationMs,
                                    isDevelopmentContent = entity.isDevelopmentContent,
                                    completedAtEpochMs = entity.completedAtEpochMs,
                                )
                            }
                    }
            },
        )
    }.flowOn(dispatchers.io)

    override suspend fun ensureTodayChallenge(): DailyChallengeSummary = withContext(dispatchers.io) {
        ensureTodayChallengeForOwner(currentOwnerId())
    }

    private suspend fun ensureTodayChallengeForOwner(ownerId: String): DailyChallengeSummary {
        seedImporter.ensureSeeded()
        val nowEpochMs = clock.nowEpochMs()
        val todayKey = KarachiTime.dateKeyForEpochMs(nowEpochMs)

        val existing = dailyChallengeDao.getChallengeWithQuestions(todayKey, ownerId)
        if (existing != null && (!onlyVerifiedPublished || !existing.challenge.isDevelopmentContent)) {
            return existing.toSummary()
        }

        val candidates = loadCandidates()
        val recentIds = dailyChallengeDao.getRecentChallengedQuestionIds(
            sinceDateKey = KarachiTime.shiftDateKey(todayKey, -Phase4Constants.DAILY_CHALLENGE_RECENT_LOOKBACK_DAYS),
            excludeDateKey = todayKey,
            ownerId = ownerId,
        ).toSet()

        return when (
            val generation = generateDailyChallengeUseCase(
                dateKey = todayKey,
                nowEpochMs = nowEpochMs,
                candidates = candidates,
                recentlyChallengedQuestionIds = recentIds,
                isDebugContentAllowed = questionRepository.isDebugContentAllowed,
            )
        ) {
            is DailyChallengeGenerationResult.Unavailable -> {
                DailyChallengeSummary(
                    dateKey = todayKey,
                    challengeId = "dc_$todayKey",
                    isAvailable = false,
                    unavailableReason = generation.reason,
                    eligibleQuestionCount = generation.eligibleCount,
                    requiredQuestionCount = generation.requiredCount,
                )
            }
            is DailyChallengeGenerationResult.Ready -> {
                val challengeEntity = DailyChallengeEntity(
                    ownerId = ownerId,
                    dateKey = todayKey,
                    challengeId = "dc_$todayKey",
                    isDevelopmentContent = generation.isDevelopmentContent,
                    questionCount = generation.selectedQuestions.size,
                    practiceSessionId = null,
                    status = DailyChallengeStatus.NOT_STARTED,
                    correctCount = 0,
                    wrongCount = 0,
                    unansweredCount = generation.selectedQuestions.size,
                    durationMs = 0L,
                    createdAtEpochMs = nowEpochMs,
                    startedAtEpochMs = null,
                    completedAtEpochMs = null,
                    updatedAtEpochMs = nowEpochMs,
                )
                val questionEntities = generation.selectedQuestions.mapIndexed { index, q ->
                    DailyChallengeQuestionEntity(
                        ownerId = ownerId,
                        dateKey = todayKey,
                        orderIndex = index,
                        questionId = q.questionId,
                    )
                }
                dailyChallengeDao.insertChallengeWithQuestions(challengeEntity, questionEntities)
                dailyChallengeDao.getChallengeWithQuestions(todayKey, ownerId)?.toSummary()
                    ?: buildUnavailableSummary(todayKey)
            }
        }
    }

    override suspend fun startOrResumeTodayChallenge(): Result<DailyChallengeStartOutcome> =
        withContext(dispatchers.io) {
            runCatching {
                val ownerId = currentOwnerId()
                val summary = ensureTodayChallengeForOwner(ownerId)
                if (!summary.isAvailable) {
                    throw IllegalStateException(
                        summary.unavailableReason ?: "Daily Challenge is currently unavailable.",
                    )
                }

                database.withTransaction {
                    val fresh = dailyChallengeDao.getChallengeWithQuestions(summary.dateKey, ownerId)
                        ?: error("Daily challenge ${summary.dateKey} not found.")
                    val challenge = fresh.challenge

                    if (challenge.status == DailyChallengeStatus.COMPLETED) {
                        return@withTransaction DailyChallengeStartOutcome.AlreadyCompleted(challenge.practiceSessionId)
                    }

                    val existingSessionId = challenge.practiceSessionId
                    if (existingSessionId != null) {
                        val existingSession = practiceDao.getSessionEntity(existingSessionId)
                        if (existingSession != null && existingSession.ownerId == ownerId) {
                            return@withTransaction if (existingSession.status == PracticeSessionStatus.COMPLETED) {
                                DailyChallengeStartOutcome.AlreadyCompleted(existingSession.sessionId)
                            } else {
                                DailyChallengeStartOutcome.OpenSession(existingSession.sessionId)
                            }
                        }
                    }

                    val orderedIds = fresh.questions.sortedBy { it.orderIndex }.map { it.questionId }
                    val nowEpochMs = clock.nowEpochMs()
                    val sessionId = UUID.randomUUID().toString()
                    val sessionEntity = PracticeSessionEntity(
                        sessionId = sessionId,
                        practiceMode = PracticeMode.DAILY_CHALLENGE,
                        feedbackMode = FeedbackMode.IMMEDIATE,
                        title = "Daily Challenge • ${challenge.dateKey}",
                        filterTopicId = null,
                        filterExamId = null,
                        difficultyFilter = DifficultyFilter.MIXED,
                        attemptFilter = AttemptFilter.ALL,
                        currentQuestionIndex = 0,
                        status = PracticeSessionStatus.IN_PROGRESS,
                        totalQuestions = orderedIds.size,
                        correctCount = 0,
                        wrongCount = 0,
                        unansweredCount = orderedIds.size,
                        startedAtEpochMs = nowEpochMs,
                        completedAtEpochMs = null,
                        accumulatedTimeMs = 0L,
                        lastActiveAtEpochMs = nowEpochMs,
                        challengeDateKey = challenge.dateKey,
                        ownerId = ownerId,
                        updatedAtEpochMs = nowEpochMs,
                    )
                    val sessionQuestions = orderedIds.mapIndexed { index, qId ->
                        PracticeSessionQuestionEntity(
                            sessionId = sessionId,
                            orderIndex = index,
                            questionId = qId,
                        )
                    }
                    val created = practiceDao.createSessionWithQuestions(
                        session = sessionEntity,
                        subjectFilters = emptyList(),
                        sessionQuestions = sessionQuestions,
                    )
                    check(created) { "Failed to create daily challenge practice session." }
                    dailyChallengeDao.attachPracticeSession(
                        dateKey = challenge.dateKey,
                        practiceSessionId = sessionId,
                        status = DailyChallengeStatus.IN_PROGRESS,
                        startedAtEpochMs = nowEpochMs,
                        ownerId = ownerId,
                    )
                    DailyChallengeStartOutcome.OpenSession(sessionId)
                }
            }
        }

    private suspend fun loadCandidates(): List<DailyChallengeQuestionCandidate> {
        val matchingIds = questionRepository.getMatchingQuestionIds(
            subjectIds = emptySet(),
            topicId = null,
            difficulty = null,
            examId = null,
            attemptFilter = AttemptFilter.ALL,
        )
        val questions = questionRepository.getQuestionsByIds(matchingIds)
        val temporalExpiryBySubject = catalogDao.getActiveSubjects()
            .associate { it.subjectId to it.supportsTemporalExpiry }
        return questions.map { q ->
            DailyChallengeQuestionCandidate(
                question = q,
                supportsTemporalExpiry = temporalExpiryBySubject[q.subjectId] ?: false,
            )
        }
    }

    private suspend fun buildUnavailableSummary(dateKey: String): DailyChallengeSummary {
        val nowEpochMs = clock.nowEpochMs()
        val candidates = loadCandidates()
        val eval = generateDailyChallengeUseCase(
            dateKey = dateKey,
            nowEpochMs = nowEpochMs,
            candidates = candidates,
            recentlyChallengedQuestionIds = emptySet(),
            isDebugContentAllowed = questionRepository.isDebugContentAllowed,
        )
        return when (eval) {
            is DailyChallengeGenerationResult.Unavailable -> DailyChallengeSummary(
                dateKey = dateKey,
                challengeId = "dc_$dateKey",
                isAvailable = false,
                unavailableReason = eval.reason,
                eligibleQuestionCount = eval.eligibleCount,
                requiredQuestionCount = eval.requiredCount,
            )
            is DailyChallengeGenerationResult.Ready -> DailyChallengeSummary(
                dateKey = dateKey,
                challengeId = "dc_$dateKey",
                isAvailable = false,
                unavailableReason = "Daily Challenge is unavailable under the current content policy.",
                eligibleQuestionCount = candidates.size,
            )
        }
    }

    private suspend fun DailyChallengeWithQuestions.toSummary(): DailyChallengeSummary {
        val questionIds = questions.sortedBy { it.orderIndex }.map { it.questionId }
        val loadedQuestions = questionRepository.getQuestionsByIds(questionIds)
        val subjectMix = loadedQuestions
            .groupBy { it.subjectId to it.subjectName.ifBlank { it.subjectId } }
            .map { (pair, items) ->
                DailyChallengeSubjectMix(
                    subjectId = pair.first,
                    subjectName = pair.second,
                    questionCount = items.size,
                )
            }
            .sortedByDescending { it.questionCount }

        return DailyChallengeSummary(
            dateKey = challenge.dateKey,
            challengeId = challenge.challengeId,
            isAvailable = true,
            eligibleQuestionCount = challenge.questionCount,
            questionCount = challenge.questionCount,
            status = challenge.status,
            practiceSessionId = challenge.practiceSessionId,
            correctCount = challenge.correctCount,
            wrongCount = challenge.wrongCount,
            unansweredCount = challenge.unansweredCount,
            durationMs = challenge.durationMs,
            isDevelopmentContent = challenge.isDevelopmentContent,
            subjectMix = subjectMix,
            completedAtEpochMs = challenge.completedAtEpochMs,
        )
    }
}
