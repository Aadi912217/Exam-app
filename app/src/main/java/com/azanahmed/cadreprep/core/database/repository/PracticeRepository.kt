package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.dao.CatalogDao
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.PracticeDao
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionSubjectFilterEntity
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeAnswer
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeReviewItem
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.PracticeSessionDetail
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import java.util.Calendar
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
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

class RoomPracticeRepository(
    private val practiceDao: PracticeDao,
    private val catalogDao: CatalogDao,
    private val questionRepository: QuestionRepository,
    private val interactionDao: InteractionDao,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val random: Random = Random.Default,
) : PracticeRepository {

    override fun observeInProgressSession(): Flow<PracticeSession?> =
        practiceDao.observeLatestInProgressSession()
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override fun observeCompletedSessions(): Flow<List<PracticeSession>> =
        practiceDao.observeCompletedSessions()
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
                    )
                }
            }
            .flowOn(dispatchers.io)

    override fun observeSessionDetail(sessionId: String): Flow<PracticeSessionDetail?> =
        combine(
            practiceDao.observeSessionWithRelations(sessionId),
            interactionDao.observeBookmarkedQuestionIds(),
        ) { sessionRel, bookmarkedIds ->
            if (sessionRel == null) {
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
        }.flowOn(dispatchers.io)

    override fun observeTodayAnsweredCount(): Flow<Int> {
        val startOfDayMs = startOfLocalDayEpochMs(clock.nowEpochMs())
        return practiceDao.observeDistinctAnsweredTodayCount(startOfDayMs)
            .flowOn(dispatchers.io)
    }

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
        feedbackMode: FeedbackMode,
    ): Result<PracticeSession> = withContext(dispatchers.io) {
        runCatching {
            val bookmarkedIds = interactionDao.getBookmarkedQuestionIds()
            val visibleQuestions = questionRepository.getQuestionsByIds(bookmarkedIds)
            if (visibleQuestions.isEmpty()) {
                throw NoMatchingQuestionsException(
                    "No eligible bookmarked questions are currently available.",
                )
            }
            val selectedIds = visibleQuestions.map { it.questionId }.distinct()
            val now = clock.nowEpochMs()
            val sessionId = UUID.randomUUID().toString()

            val sessionEntity = PracticeSessionEntity(
                sessionId = sessionId,
                practiceMode = PracticeMode.RANDOM,
                feedbackMode = feedbackMode,
                title = "Bookmarked Questions Practice",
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
            )

            val sessionQuestions = selectedIds.mapIndexed { index, questionId ->
                PracticeSessionQuestionEntity(
                    sessionId = sessionId,
                    orderIndex = index,
                    questionId = questionId,
                )
            }

            val created = practiceDao.createSessionWithQuestions(
                session = sessionEntity,
                subjectFilters = emptyList(),
                sessionQuestions = sessionQuestions,
            )
            check(created) { "Failed to create bookmarked practice session." }
            practiceDao.getSessionWithRelations(sessionId)?.toDomain()
                ?: error("Created session not found.")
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
            val answerEntity = PracticeAnswerEntity(
                sessionId = sessionId,
                questionId = questionId,
                selectedOptionId = selectedOptionId,
                isCorrect = selectedOptionId == question.correctOptionId,
                answeringDurationMs = answeringDurationMs.coerceAtLeast(0L),
                answeredAtEpochMs = now,
            )
            practiceDao.saveAnswerAndUpdateSession(
                answer = answerEntity,
                currentIndex = currentQuestionIndex,
                accumulatedTimeMs = accumulatedTimeMs.coerceAtLeast(0L),
            )
            answerEntity.toDomain()
        }
    }

    override suspend fun updateSessionProgress(
        sessionId: String,
        currentQuestionIndex: Int,
        accumulatedTimeMs: Long,
    ) {
        withContext(dispatchers.io) {
            practiceDao.updateSessionPositionAndTime(
                sessionId = sessionId,
                currentIndex = currentQuestionIndex.coerceAtLeast(0),
                accumulatedTimeMs = accumulatedTimeMs.coerceAtLeast(0L),
                lastActiveAtEpochMs = clock.nowEpochMs(),
            )
        }
    }

    override suspend fun completeSession(
        sessionId: String,
        accumulatedTimeMs: Long,
    ): Result<PracticeSession> = withContext(dispatchers.io) {
        runCatching {
            practiceDao.completeSessionIdempotently(
                sessionId = sessionId,
                completedAtEpochMs = clock.nowEpochMs(),
                accumulatedTimeMs = accumulatedTimeMs.coerceAtLeast(0L),
            )
            practiceDao.getSessionWithRelations(sessionId)?.toDomain()
                ?: error("Session $sessionId not found.")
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
        }

    private fun DifficultyFilter.toDifficultyOrNull(): Difficulty? = when (this) {
        DifficultyFilter.MIXED -> null
        DifficultyFilter.EASY -> Difficulty.EASY
        DifficultyFilter.MEDIUM -> Difficulty.MEDIUM
        DifficultyFilter.HARD -> Difficulty.HARD
    }

    private fun startOfLocalDayEpochMs(nowEpochMs: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }
}
