package com.azanahmed.cadreprep.core.database.repository

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.dao.DailyChallengeDao
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.dao.ProgressDao
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionSubjectFilterEntity
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PracticeAnswer
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeReviewItem
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.PracticeSessionDetail
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class NoMatchingQuestionsException(message: String) : IllegalStateException(message)

interface PracticeRepository {
    fun observeInProgressSession(): Flow<PracticeSession?>

    fun observeCompletedSessions(): Flow<List<PracticeSession>>

    fun observeSessionDetail(sessionId: String): Flow<PracticeSessionDetail?>

    fun observeTodayAnsweredCount(): Flow<Int>

    fun observeMatchingQuestionCount(config: PracticeSetupConfig): Flow<Int>

    fun observeAvailableQuestionCount(): Flow<Int>

    suspend fun createSession(config: PracticeSetupConfig): Result<PracticeSession>

    suspend fun createBookmarkedPracticeSession(
        subjectId: String? = null,
        feedbackMode: FeedbackMode = FeedbackMode.IMMEDIATE,
    ): Result<PracticeSession>

    suspend fun createMistakesRevisionSession(
        questionIds: List<String>,
        title: String = "Mistakes Revision",
        feedbackMode: FeedbackMode = FeedbackMode.IMMEDIATE,
    ): Result<PracticeSession>

    suspend fun saveAnswer(
        sessionId: String,
        questionId: String,
        selectedOptionId: String,
        answeringDurationMs: Long,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ): Result<PracticeAnswer>

    suspend fun clearAnswer(
        sessionId: String,
        questionId: String,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ): Result<Unit>

    suspend fun updateSessionProgress(
        sessionId: String,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    )

    suspend fun completeSession(
        sessionId: String,
        accumulatedTimeMs: Long,
    ): Result<PracticeSession>
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomPracticeRepository(
    private val database: CadrePrepDatabase,
    private val practiceDao: PracticeDao,
    private val catalogDao: CatalogDao,
    private val questionRepository: QuestionRepository,
    private val interactionDao: InteractionDao,
    private val progressDao: ProgressDao,
    private val dailyChallengeDao: DailyChallengeDao,
    private val questionProgressRepository: QuestionProgressRepository,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val random: Random = Random.Default,
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
) : PracticeRepository {

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeInProgressSession(): Flow<PracticeSession?> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                practiceDao.observeLatestInProgressSession(ownerId)
            }
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override fun observeCompletedSessions(): Flow<List<PracticeSession>> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                practiceDao.observeCompletedSessions(ownerId)
            }
            .map { sessions ->
                sessions.map { entity ->
                    PracticeSession(
                        sessionId = entity.sessionId,
                        practiceMode = entity.practiceMode,
                        feedbackMode = entity.feedbackMode,
                        title = entity.title,
                        filterSubjectIds = emptyList(),
                        filterTopicId = entity.filterTopicId,
                        filterExamId = entity.filterExamId,
                        difficultyFilter = entity.difficultyFilter,
                        attemptFilter = entity.attemptFilter,
                        orderedQuestionIds = emptyList(),
                        currentQuestionIndex = entity.currentQuestionIndex,
                        status = entity.status,
                        totalQuestions = entity.totalQuestions,
                        correctCount = entity.correctCount,
                        wrongCount = entity.wrongCount,
                        unansweredCount = entity.unansweredCount,
                        startedAtEpochMs = entity.startedAtEpochMs,
                        completedAtEpochMs = entity.completedAtEpochMs,
                        accumulatedTimeMs = entity.accumulatedTimeMs,
                        lastActiveAtEpochMs = entity.lastActiveAtEpochMs,
                        challengeDateKey = entity.challengeDateKey,
                    )
                }
            }
            .flowOn(dispatchers.io)

    override fun observeSessionDetail(sessionId: String): Flow<PracticeSessionDetail?> =
        ownerIdFlow().flatMapLatest { ownerId ->
            combine(
                practiceDao.observeSessionWithRelations(sessionId),
                interactionDao.observeBookmarkedQuestionIds(ownerId),
            ) { sessionRel, bookmarkedIds ->
                if (sessionRel == null || sessionRel.session.ownerId != ownerId) {
                    null
                } else {
                    val orderedIds = sessionRel.sessionQuestions
                        .sortedBy { it.orderIndex }
                        .map { it.questionId }
                    val questions = questionRepository.getQuestionsByIds(orderedIds)
                    val questionsById = questions.associateBy { it.questionId }
                    val answersByQuestionId = sessionRel.answers.associate { it.questionId to it.toDomain() }
                    val bookmarkedSet = bookmarkedIds.toSet()

                    val items = sessionRel.sessionQuestions
                        .sortedBy { it.orderIndex }
                        .mapNotNull { sq ->
                            val q = questionsById[sq.questionId] ?: return@mapNotNull null
                            PracticeReviewItem(
                                orderIndex = sq.orderIndex,
                                question = q,
                                answer = answersByQuestionId[sq.questionId],
                                isBookmarked = sq.questionId in bookmarkedSet,
                            )
                        }
                    PracticeSessionDetail(
                        session = sessionRel.toDomain(),
                        items = items,
                    )
                }
            }
        }.flowOn(dispatchers.io)

    override fun observeTodayAnsweredCount(): Flow<Int> = flow {
        val dateKey = KarachiTime.dateKeyForEpochMs(clock.nowEpochMs())
        emitAll(
            ownerIdFlow().flatMapLatest { ownerId ->
                progressDao.observeDistinctAnsweredForDateKey(
                    karachiDateKey = dateKey,
                    onlyVerifiedPublished = !questionRepository.isDebugContentAllowed,
                    ownerId = ownerId,
                )
            },
        )
    }.flowOn(dispatchers.io)

    override fun observeMatchingQuestionCount(config: PracticeSetupConfig): Flow<Int> {
        val resolved = resolveFilterParameters(config)
        return questionRepository.observeMatchingQuestionCount(
            subjectIds = resolved.subjectIds,
            topicId = resolved.topicId,
            difficulty = resolved.difficulty,
            examId = resolved.examId,
            attemptFilter = config.attemptFilter,
        )
    }

    override fun observeAvailableQuestionCount(): Flow<Int> =
        questionRepository.observeAvailableQuestionCount()

    override suspend fun createSession(config: PracticeSetupConfig): Result<PracticeSession> =
        withContext(dispatchers.io) {
            runCatching {
                val ownerId = currentOwnerId()
                val resolved = resolveFilterParameters(config)
                val matchingIds = questionRepository.getMatchingQuestionIds(
                    subjectIds = resolved.subjectIds,
                    topicId = resolved.topicId,
                    difficulty = resolved.difficulty,
                    examId = resolved.examId,
                    attemptFilter = config.attemptFilter,
                )
                if (matchingIds.isEmpty()) {
                    throw NoMatchingQuestionsException(
                        "No eligible questions match the selected practice configuration.",
                    )
                }

                val targetCount = config.targetQuestionCount.coerceAtLeast(1)
                val selectedIds = matchingIds
                    .distinct()
                    .shuffled(random)
                    .take(targetCount)

                val title = buildSessionTitle(config)
                val now = clock.nowEpochMs()
                val sessionId = UUID.randomUUID().toString()

                val sessionEntity = PracticeSessionEntity(
                    sessionId = sessionId,
                    practiceMode = config.mode,
                    feedbackMode = config.feedbackMode,
                    title = title,
                    filterTopicId = resolved.topicId,
                    filterExamId = resolved.examId,
                    difficultyFilter = config.difficultyFilter,
                    attemptFilter = config.attemptFilter,
                    currentQuestionIndex = 0,
                    status = PracticeSessionStatus.IN_PROGRESS,
                    totalQuestions = selectedIds.size,
                    correctCount = 0,
                    wrongCount = 0,
                    unansweredCount = selectedIds.size,
                    startedAtEpochMs = now,
                    completedAtEpochMs = null,
                    accumulatedTimeMs = 0L,
                    lastActiveAtEpochMs = now,
                    ownerId = ownerId,
                    updatedAtEpochMs = now,
                )

                val subjectFilterEntities = resolved.subjectIds.map { subjectId ->
                    PracticeSessionSubjectFilterEntity(
                        sessionId = sessionId,
                        subjectId = subjectId,
                    )
                }

                val sessionQuestions = selectedIds.mapIndexed { index, questionId ->
                    PracticeSessionQuestionEntity(
                        sessionId = sessionId,
                        orderIndex = index,
                        questionId = questionId,
                    )
                }

                val created = practiceDao.createSessionWithQuestions(
                    session = sessionEntity,
                    subjectFilters = subjectFilterEntities,
                    sessionQuestions = sessionQuestions,
                )
                check(created) { "Failed to persist new practice session." }
                practiceDao.getSessionWithRelations(sessionId)?.toDomain()
                    ?: error("Created session not found.")
            }
        }

    override suspend fun createBookmarkedPracticeSession(
        subjectId: String?,
        feedbackMode: FeedbackMode,
    ): Result<PracticeSession> = withContext(dispatchers.io) {
        runCatching {
            val ownerId = currentOwnerId()
            val bookmarkedIds = interactionDao.getBookmarkedQuestionIds(ownerId)
            val visibleQuestions = questionRepository.getQuestionsByIds(bookmarkedIds)
                .filter { subjectId == null || it.subjectId == subjectId }
            if (visibleQuestions.isEmpty()) {
                throw NoMatchingQuestionsException(
                    "No eligible bookmarked questions are currently available.",
                )
            }
            val selectedIds = visibleQuestions.map { it.questionId }.distinct()
            val title = if (subjectId != null) {
                val subjectName = catalogDao.getSubjectById(subjectId)?.name ?: "Subject"
                "Bookmarked Revision • $subjectName"
            } else {
                "Bookmarked Questions Practice"
            }

            createDirectQuestionSession(
                ownerId = ownerId,
                mode = PracticeMode.BOOKMARK_REVISION,
                feedbackMode = feedbackMode,
                title = title,
                subjectIds = listOfNotNull(subjectId),
                selectedIds = selectedIds,
            )
        }
    }

    override suspend fun createMistakesRevisionSession(
        questionIds: List<String>,
        title: String,
        feedbackMode: FeedbackMode,
    ): Result<PracticeSession> = withContext(dispatchers.io) {
        runCatching {
            val ownerId = currentOwnerId()
            val distinctIds = questionIds.distinct()
            val visibleQuestions = questionRepository.getQuestionsByIds(distinctIds)
            if (visibleQuestions.isEmpty()) {
                throw NoMatchingQuestionsException(
                    "No eligible mistake questions are currently available for revision.",
                )
            }
            val selectedIds = visibleQuestions.map { it.questionId }.distinct()
            createDirectQuestionSession(
                ownerId = ownerId,
                mode = PracticeMode.MISTAKES_REVISION,
                feedbackMode = feedbackMode,
                title = title,
                subjectIds = emptyList(),
                selectedIds = selectedIds,
            )
        }
    }

    override suspend fun saveAnswer(
        sessionId: String,
        questionId: String,
        selectedOptionId: String,
        answeringDurationMs: Long,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ): Result<PracticeAnswer> = withContext(dispatchers.io) {
        runCatching {
            val question = questionRepository.getQuestionById(questionId)
                ?: error("Question $questionId is unavailable.")
            val validOption = question.options.any { it.optionId == selectedOptionId }
            require(validOption) { "Invalid optionId $selectedOptionId for $questionId." }

            val now = clock.nowEpochMs()
            val safeDuration = answeringDurationMs.coerceAtLeast(0L)
            val safeAccumulated = accumulatedTimeMs.coerceAtLeast(0L)
            val answerEntity = PracticeAnswerEntity(
                sessionId = sessionId,
                questionId = questionId,
                selectedOptionId = selectedOptionId,
                isCorrect = selectedOptionId == question.correctOptionId,
                answeringDurationMs = safeDuration,
                answeredAtEpochMs = now,
            )

            database.withTransaction {
                val existing = practiceDao.getSessionEntity(sessionId)
                    ?: error("Session $sessionId not found.")
                if (existing.status == PracticeSessionStatus.IN_PROGRESS) {
                    practiceDao.saveAnswerAndUpdateSession(
                        answer = answerEntity,
                        currentIndex = currentQuestionIndex,
                        accumulatedTimeMs = safeAccumulated,
                    )
                    val sourceType = if (existing.practiceMode == PracticeMode.DAILY_CHALLENGE || existing.challengeDateKey != null) {
                        AttemptSourceType.DAILY_CHALLENGE
                    } else {
                        AttemptSourceType.PRACTICE
                    }
                    questionProgressRepository.recordAttemptInsideTransaction(
                        QuestionAttemptInput(
                            sourceType = sourceType,
                            sourceId = sessionId,
                            question = question,
                            selectedOptionId = selectedOptionId,
                            answeringDurationMs = safeDuration,
                            answeredAtEpochMs = now,
                            isMistakeRevision = existing.practiceMode == PracticeMode.MISTAKES_REVISION,
                            ownerIdOverride = existing.ownerId,
                        ),
                    )
                    syncDailyChallengeProgressInsideTransaction(sessionId, completedAtEpochMs = null)
                }
            }
            answerEntity.toDomain()
        }
    }

    override suspend fun clearAnswer(
        sessionId: String,
        questionId: String,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            val now = clock.nowEpochMs()
            val safeAccumulated = accumulatedTimeMs.coerceAtLeast(0L)
            database.withTransaction {
                val existing = practiceDao.getSessionEntity(sessionId)
                    ?: error("Session $sessionId not found.")
                if (existing.status != PracticeSessionStatus.IN_PROGRESS) return@withTransaction
                if (existing.feedbackMode == FeedbackMode.IMMEDIATE) {
                    throw IllegalStateException("Cannot clear locked answer in immediate feedback mode.")
                }

                practiceDao.clearAnswerAndUpdateSession(
                    sessionId = sessionId,
                    questionId = questionId,
                    currentIndex = currentQuestionIndex,
                    accumulatedTimeMs = safeAccumulated,
                    nowEpochMs = now,
                )
                val sourceType = if (existing.practiceMode == PracticeMode.DAILY_CHALLENGE || existing.challengeDateKey != null) {
                    AttemptSourceType.DAILY_CHALLENGE
                } else {
                    AttemptSourceType.PRACTICE
                }
                questionProgressRepository.deleteAttemptInsideTransaction(
                    sourceType = sourceType,
                    sourceId = sessionId,
                    questionId = questionId,
                )
                syncDailyChallengeProgressInsideTransaction(sessionId, completedAtEpochMs = null)
            }
        }
    }

    override suspend fun updateSessionProgress(
        sessionId: String,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ) {
        withContext(dispatchers.io) {
            val now = clock.nowEpochMs()
            val safeTime = accumulatedTimeMs.coerceAtLeast(0L)
            database.withTransaction {
                practiceDao.updateSessionPositionAndTime(
                    sessionId = sessionId,
                    currentIndex = currentQuestionIndex.coerceAtLeast(0),
                    accumulatedTimeMs = safeTime,
                    lastActiveAtEpochMs = now,
                )
                syncDailyChallengeProgressInsideTransaction(sessionId, completedAtEpochMs = null)
            }
        }
    }

    override suspend fun completeSession(
        sessionId: String,
        accumulatedTimeMs: Long,
    ): Result<PracticeSession> = withContext(dispatchers.io) {
        runCatching {
            val now = clock.nowEpochMs()
            val safeTime = accumulatedTimeMs.coerceAtLeast(0L)
            database.withTransaction {
                practiceDao.completeSessionIdempotently(
                    sessionId = sessionId,
                    completedAtEpochMs = now,
                    accumulatedTimeMs = safeTime,
                )
                syncDailyChallengeProgressInsideTransaction(sessionId, completedAtEpochMs = now)
                val rel = practiceDao.getSessionWithRelations(sessionId)
                if (rel != null && syncOutboxWriter != null) {
                    val qIds = rel.sessionQuestions.map { it.questionId }
                    val questions = questionRepository.getQuestionsByIds(qIds)
                    val containsNonProduction = questions.size != qIds.size ||
                        questions.any { !it.isProductionApproved }
                    syncOutboxWriter.enqueuePracticeSession(
                        ownerId = rel.session.ownerId,
                        entity = rel.session,
                        containsNonProductionQuestions = containsNonProduction,
                    )
                }
            }
            practiceDao.getSessionWithRelations(sessionId)?.toDomain()
                ?: error("Session $sessionId not found.")
        }
    }

    private suspend fun createDirectQuestionSession(
        ownerId: String,
        mode: PracticeMode,
        feedbackMode: FeedbackMode,
        title: String,
        subjectIds: List<String>,
        selectedIds: List<String>,
    ): PracticeSession {
        val now = clock.nowEpochMs()
        val sessionId = UUID.randomUUID().toString()
        val sessionEntity = PracticeSessionEntity(
            sessionId = sessionId,
            practiceMode = mode,
            feedbackMode = feedbackMode,
            title = title,
            filterTopicId = null,
            filterExamId = null,
            difficultyFilter = DifficultyFilter.MIXED,
            attemptFilter = AttemptFilter.ALL,
            currentQuestionIndex = 0,
            status = PracticeSessionStatus.IN_PROGRESS,
            totalQuestions = selectedIds.size,
            correctCount = 0,
            wrongCount = 0,
            unansweredCount = selectedIds.size,
            startedAtEpochMs = now,
            completedAtEpochMs = null,
            accumulatedTimeMs = 0L,
            lastActiveAtEpochMs = now,
            ownerId = ownerId,
            updatedAtEpochMs = now,
        )
        val filters = subjectIds.distinct().map { subjectId ->
            PracticeSessionSubjectFilterEntity(sessionId = sessionId, subjectId = subjectId)
        }
        val sessionQuestions = selectedIds.mapIndexed { index, questionId ->
            PracticeSessionQuestionEntity(
                sessionId = sessionId,
                orderIndex = index,
                questionId = questionId,
            )
        }
        val created = practiceDao.createSessionWithQuestions(
            session = sessionEntity,
            subjectFilters = filters,
            sessionQuestions = sessionQuestions,
        )
        check(created) { "Failed to create practice session." }
        return practiceDao.getSessionWithRelations(sessionId)?.toDomain()
            ?: error("Created session not found.")
    }

    private suspend fun syncDailyChallengeProgressInsideTransaction(
        sessionId: String,
        completedAtEpochMs: Long?,
    ) {
        val session = practiceDao.getSessionEntity(sessionId) ?: return
        val dateKey = session.challengeDateKey ?: return
        val ownerId = session.ownerId
        val existingWithQuestions = dailyChallengeDao.getChallengeWithQuestions(
            dateKey = dateKey,
            ownerId = ownerId,
        ) ?: return
        val existingChallenge = existingWithQuestions.challenge

        val isCompleted = session.status == PracticeSessionStatus.COMPLETED || completedAtEpochMs != null
        val targetStatus = if (isCompleted) {
            DailyChallengeStatus.COMPLETED
        } else {
            DailyChallengeStatus.IN_PROGRESS
        }
        val finalCompletedAt = existingChallenge.completedAtEpochMs
            ?: session.completedAtEpochMs
            ?: completedAtEpochMs
        val now = clock.nowEpochMs()
        dailyChallengeDao.updateChallengeStats(
            dateKey = dateKey,
            status = targetStatus,
            correctCount = session.correctCount,
            wrongCount = session.wrongCount,
            unansweredCount = session.unansweredCount,
            durationMs = session.accumulatedTimeMs,
            completedAtEpochMs = if (targetStatus == DailyChallengeStatus.COMPLETED) finalCompletedAt else null,
            updatedAtEpochMs = now,
            ownerId = ownerId,
        )
        if (targetStatus == DailyChallengeStatus.COMPLETED && syncOutboxWriter != null) {
            val updatedChallenge = dailyChallengeDao.getChallengeEntity(dateKey = dateKey, ownerId = ownerId)
            if (updatedChallenge != null) {
                syncOutboxWriter.enqueueDailyChallenge(
                    ownerId = ownerId,
                    challenge = updatedChallenge,
                    questions = existingWithQuestions.questions,
                )
            }
        }
    }

    private data class ResolvedFilterParams(
        val subjectIds: Set<String>,
        val topicId: String?,
        val difficulty: Difficulty?,
        val examId: String?,
    )

    private fun resolveFilterParameters(config: PracticeSetupConfig): ResolvedFilterParams =
        when (config.mode) {
            PracticeMode.SUBJECT -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = config.selectedTopicId,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = null,
            )
            PracticeMode.TOPIC -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = config.selectedTopicId,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = null,
            )
            PracticeMode.RANDOM -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = null,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = config.selectedExamProfileId,
            )
            PracticeMode.DIFFICULTY -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = null,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = null,
            )
            PracticeMode.EXAM -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = null,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = config.selectedExamProfileId,
            )
            PracticeMode.MISTAKES_REVISION,
            PracticeMode.BOOKMARK_REVISION,
            PracticeMode.DAILY_CHALLENGE,
            -> ResolvedFilterParams(
                subjectIds = config.selectedSubjectIds,
                topicId = config.selectedTopicId,
                difficulty = config.difficultyFilter.toDifficultyOrNull(),
                examId = config.selectedExamProfileId,
            )
        }

    private suspend fun buildSessionTitle(config: PracticeSetupConfig): String =
        when (config.mode) {
            PracticeMode.SUBJECT -> {
                val subjectId = config.selectedSubjectIds.firstOrNull()
                val subjectName = subjectId?.let { catalogDao.getSubjectById(it)?.name }
                subjectName ?: "Subject Practice"
            }
            PracticeMode.TOPIC -> {
                val topicName = config.selectedTopicId?.let { id ->
                    catalogDao.getAllActiveTopics().firstOrNull { it.topicId == id }?.name
                }
                topicName ?: "Topic Practice"
            }
            PracticeMode.RANDOM -> {
                if (config.selectedSubjectIds.isEmpty()) {
                    "Random Mixed Drill • All Subjects"
                } else {
                    "Random Mixed Drill • ${config.selectedSubjectIds.size} Subjects"
                }
            }
            PracticeMode.DIFFICULTY -> {
                "${config.difficultyFilter.label} Difficulty Practice"
            }
            PracticeMode.EXAM -> {
                val examTitle = config.selectedExamProfileId?.let { id ->
                    catalogDao.getExamById(id)?.exam?.title
                }
                examTitle ?: "Exam-Specific Prep"
            }
            PracticeMode.MISTAKES_REVISION -> "Mistakes Revision"
            PracticeMode.BOOKMARK_REVISION -> "Bookmarked Questions Practice"
            PracticeMode.DAILY_CHALLENGE -> "Daily Challenge"
        }

    private fun DifficultyFilter.toDifficultyOrNull(): Difficulty? = when (this) {
        DifficultyFilter.MIXED -> null
        DifficultyFilter.EASY -> Difficulty.EASY
        DifficultyFilter.MEDIUM -> Difficulty.MEDIUM
        DifficultyFilter.HARD -> Difficulty.HARD
    }
}
