package com.azanahmed.cadreprep.feature.mockexam.data

import androidx.room.withTransaction
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.CadrePrepDatabase
import com.azanahmed.cadreprep.core.database.dao.InteractionDao
import com.azanahmed.cadreprep.core.database.dao.MockExamDao
import com.azanahmed.cadreprep.core.database.entity.MockAttemptAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptQuestionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptSectionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptWithRelations
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.repository.QuestionAttemptInput
import com.azanahmed.cadreprep.core.database.repository.QuestionProgressRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.database.seed.SeedImporter
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.sync.ActiveOwnerProvider
import com.azanahmed.cadreprep.core.sync.SyncOutboxWriter
import com.azanahmed.cadreprep.feature.mockexam.domain.BlueprintValidationResult
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockAnomalyType
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockRecoveryPolicy
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockRecoveryResult
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.GetRemainingTimeUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptDetail
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptResult
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintPublicationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintValidator
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintVerificationStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.MockQuestionConstraint
import com.azanahmed.cadreprep.feature.mockexam.domain.MockSectionBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.ScoreMockAttemptUseCase
import java.math.BigDecimal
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

class InsufficientQuestionsForMockException(message: String) : IllegalStateException(message)
class MockBlueprintValidationException(message: String) : IllegalArgumentException(message)
class MockAttemptLockedException(message: String) : IllegalStateException(message)

class RoomMockBlueprintRepository(
    private val mockExamDao: MockExamDao,
    private val questionRepository: QuestionRepository,
    private val seedImporter: SeedImporter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val validator: MockBlueprintValidator = MockBlueprintValidator(),
) : MockBlueprintRepository {

    override val isDebugContentAllowed: Boolean
        get() = questionRepository.isDebugContentAllowed

    override fun observePublishedBlueprints(): Flow<List<MockExamBlueprint>> = flow {
        seedImporter.ensureSeeded()
        emitAll(
            mockExamDao.observePublishedBlueprints()
                .map { list -> list.map { it.toDomain() } },
        )
    }.flowOn(dispatchers.io)

    override suspend fun getPublishedBlueprints(): List<MockExamBlueprint> =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            mockExamDao.getPublishedBlueprints().map { it.toDomain() }
        }

    override suspend fun getBlueprintById(blueprintId: String): MockExamBlueprint? =
        withContext(dispatchers.io) {
            seedImporter.ensureSeeded()
            mockExamDao.getBlueprintWithRelations(blueprintId)?.toDomain()
        }

    override fun observeEligibleQuestionCountForCustom(config: CustomMockConfig): Flow<Int> =
        questionRepository.observeMatchingQuestionCount(
            subjectIds = config.selectedSubjectIds,
            topicId = null,
            difficulty = config.difficulty,
            examId = config.examId,
            attemptFilter = AttemptFilter.ALL,
        )

    override suspend fun getEligibleQuestionCountForCustom(config: CustomMockConfig): Int =
        withContext(dispatchers.io) {
            questionRepository.getMatchingQuestionIds(
                subjectIds = config.selectedSubjectIds,
                topicId = null,
                difficulty = config.difficulty,
                examId = config.examId,
                attemptFilter = AttemptFilter.ALL,
            ).size
        }

    suspend fun saveBlueprint(blueprint: MockExamBlueprint): Result<MockExamBlueprint> =
        withContext(dispatchers.io) {
            runCatching {
                when (val validation = validator.validateBlueprint(blueprint)) {
                    is BlueprintValidationResult.Invalid -> {
                        throw MockBlueprintValidationException(validation.reasons.joinToString(" "))
                    }
                    BlueprintValidationResult.Valid -> Unit
                }
                mockExamDao.saveFullBlueprint(
                    blueprint = blueprint.toEntity(),
                    sources = blueprint.sources.map { it.toEntity(blueprint.blueprintId) },
                    sections = blueprint.sections.sortedBy { it.orderIndex }
                        .map { it.toEntity(blueprint.blueprintId) },
                )
                blueprint
            }
        }

    override suspend fun saveCustomBlueprint(config: CustomMockConfig): Result<MockExamBlueprint> =
        withContext(dispatchers.io) {
            runCatching {
                seedImporter.ensureSeeded()
                val availableCount = getEligibleQuestionCountForCustom(config)
                when (val validation = validator.validateCustomConfig(config, availableCount)) {
                    is BlueprintValidationResult.Invalid -> {
                        throw MockBlueprintValidationException(validation.reasons.joinToString(" "))
                    }
                    BlueprintValidationResult.Valid -> Unit
                }

                val now = clock.nowEpochMs()
                val blueprintId = "custom_${UUID.randomUUID()}"
                val sectionId = "custom_sec_${UUID.randomUUID()}"
                val positive = config.positiveMarks.setScale(2)
                val negative = config.negativeMarks.setScale(2)
                val blueprint = MockExamBlueprint(
                    blueprintId = blueprintId,
                    examId = config.examId,
                    authorityId = config.authorityId,
                    title = config.title.trim(),
                    description = "Custom simulation — not an official examination blueprint.",
                    blueprintType = MockBlueprintType.CUSTOM_SIMULATION,
                    verificationStatus = MockBlueprintVerificationStatus.UNVERIFIED,
                    publicationStatus = MockBlueprintPublicationStatus.PUBLISHED,
                    durationSeconds = config.durationMinutes * 60,
                    totalQuestions = config.questionCount,
                    defaultPositiveMarks = positive,
                    defaultNegativeMarks = negative,
                    unattemptedMarks = BigDecimal.ZERO.setScale(2),
                    passingPercentage = null,
                    allowPauseExit = true,
                    allowSectionJumping = true,
                    sectionLocked = false,
                    shuffleQuestions = true,
                    instructionsText = "Custom timed simulation configured by candidate. This is not an official examination blueprint or paper.",
                    contentVersion = 1,
                    sources = emptyList(),
                    sections = listOf(
                        MockSectionBlueprint(
                            sectionId = sectionId,
                            orderIndex = 0,
                            title = if (config.selectedSubjectIds.isEmpty()) {
                                "Mixed Custom Section"
                            } else {
                                "Selected Subjects (${config.selectedSubjectIds.size})"
                            },
                            questionCount = config.questionCount,
                            positiveMarks = positive,
                            negativeMarks = negative,
                            unattemptedMarks = BigDecimal.ZERO.setScale(2),
                            constraint = MockQuestionConstraint(
                                subjectIds = config.selectedSubjectIds,
                                topicId = null,
                                difficulty = config.difficulty,
                                examId = config.examId,
                            ),
                        ),
                    ),
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                )

                mockExamDao.saveFullBlueprint(
                    blueprint = blueprint.toEntity(),
                    sources = emptyList(),
                    sections = blueprint.sections.map { it.toEntity(blueprintId) },
                )
                blueprint
            }
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class RoomMockAttemptRepository(
    private val database: CadrePrepDatabase,
    private val mockExamDao: MockExamDao,
    private val questionRepository: QuestionRepository,
    private val interactionDao: InteractionDao,
    private val questionProgressRepository: QuestionProgressRepository,
    private val seedImporter: SeedImporter,
    private val dispatchers: AppDispatchers,
    private val clock: AppClock,
    private val random: Random = Random.Default,
    private val validator: MockBlueprintValidator = MockBlueprintValidator(),
    private val scoreUseCase: ScoreMockAttemptUseCase = ScoreMockAttemptUseCase(),
    private val clockPolicy: ClockRecoveryPolicy = ClockRecoveryPolicy(),
    private val activeOwnerProvider: ActiveOwnerProvider? = null,
    private val syncOutboxWriter: SyncOutboxWriter? = null,
) : MockAttemptRepository {

    private val getRemainingTimeUseCase = GetRemainingTimeUseCase(clock, clockPolicy)

    private fun ownerIdFlow(): Flow<String> =
        activeOwnerProvider?.activeOwnerId ?: flowOf(OwnerScope.GUEST_OWNER_ID)

    private suspend fun currentOwnerId(): String =
        activeOwnerProvider?.ensureInitialized() ?: OwnerScope.GUEST_OWNER_ID

    override fun observeActiveInProgressAttempt(): Flow<MockExamAttempt?> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                mockExamDao.observeLatestActiveAttempt(ownerId)
            }
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override fun observeLatestSubmittedAttempt(): Flow<MockExamAttempt?> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                mockExamDao.observeLatestSubmittedAttempt(ownerId)
            }
            .map { it?.toDomain() }
            .flowOn(dispatchers.io)

    override fun observeAllAttempts(): Flow<List<MockExamAttempt>> =
        ownerIdFlow()
            .flatMapLatest { ownerId ->
                mockExamDao.observeAllAttempts(ownerId)
            }
            .map { list -> list.map { it.toDomain() } }
            .flowOn(dispatchers.io)

    override fun observeAttemptDetail(attemptId: String): Flow<MockAttemptDetail?> =
        ownerIdFlow().flatMapLatest { ownerId ->
            combine(
                mockExamDao.observeAttemptWithRelations(attemptId),
                interactionDao.observeBookmarkedQuestionIds(ownerId),
            ) { rel, bookmarkedIds ->
                if (rel == null || rel.attempt.ownerId != ownerId) {
                    null
                } else {
                    buildAttemptDetail(rel, bookmarkedIds.toSet())
                }
            }
        }.flowOn(dispatchers.io)

    override suspend fun createAndStartAttemptFromBlueprint(blueprintId: String): Result<MockExamAttempt> =
        withContext(dispatchers.io) {
            runCatching {
                seedImporter.ensureSeeded()
                val ownerId = currentOwnerId()
                val blueprintRel = mockExamDao.getBlueprintWithRelations(blueprintId)
                    ?: throw MockBlueprintValidationException("Mock blueprint $blueprintId not found.")
                val blueprint = blueprintRel.toDomain()

                when (val validation = validator.validateBlueprint(blueprint)) {
                    is BlueprintValidationResult.Invalid -> {
                        throw MockBlueprintValidationException(validation.reasons.joinToString(" "))
                    }
                    BlueprintValidationResult.Valid -> Unit
                }

                val selectedBySection = mutableListOf<Pair<MockSectionBlueprint, List<String>>>()
                val usedQuestionIds = HashSet<String>()
                var globalOrder = 0

                blueprint.sections.sortedBy { it.orderIndex }.forEach { section ->
                    val matchingIds = questionRepository.getMatchingQuestionIds(
                        subjectIds = section.constraint.subjectIds,
                        topicId = section.constraint.topicId,
                        difficulty = section.constraint.difficulty,
                        examId = section.constraint.examId,
                        attemptFilter = AttemptFilter.ALL,
                    ).filter { it !in usedQuestionIds }

                    if (matchingIds.size < section.questionCount) {
                        throw InsufficientQuestionsForMockException(
                            if (questionRepository.isDebugContentAllowed) {
                                "Section '${section.title}' requires ${section.questionCount} unique questions, but only ${matchingIds.size} eligible questions are available."
                            } else {
                                "No verified examination questions are published for section '${section.title}' yet."
                            },
                        )
                    }

                    val picked = if (blueprint.shuffleQuestions) {
                        matchingIds.shuffled(random).take(section.questionCount)
                    } else {
                        matchingIds.take(section.questionCount)
                    }
                    usedQuestionIds.addAll(picked)
                    selectedBySection += section to picked
                }

                val allPickedIds = selectedBySection.flatMap { it.second }
                val loadedQuestions = questionRepository.getQuestionsByIds(allPickedIds)
                if (loadedQuestions.size != allPickedIds.size) {
                    throw InsufficientQuestionsForMockException(
                        "Some selected questions are not eligible under the active content policy.",
                    )
                }

                val isDevSimulation = loadedQuestions.any { !it.isProductionApproved }

                val attemptId = UUID.randomUUID().toString()
                val nowEpoch = clock.nowEpochMs()
                val nowElapsed = clock.elapsedRealtimeMs()
                val nowBoot = clock.bootCount()
                val durationMs = blueprint.durationSeconds.toLong() * 1_000L
                val deadlineEpoch = nowEpoch + durationMs

                val sourceSummary = blueprint.sources.firstOrNull()?.let { src ->
                    "${src.issuingAuthority} • ${src.sourceTitle} (${src.officialUrl})"
                }

                val attemptEntity = MockExamAttemptEntity(
                    attemptId = attemptId,
                    blueprintId = blueprint.blueprintId,
                    blueprintType = blueprint.blueprintType,
                    verificationStatus = blueprint.verificationStatus,
                    examId = blueprint.examId,
                    authorityId = blueprint.authorityId,
                    titleSnapshot = blueprint.title,
                    durationSecondsSnapshot = blueprint.durationSeconds,
                    totalQuestionsSnapshot = allPickedIds.size,
                    positiveMarksSnapshot = blueprint.defaultPositiveMarks.toPlainString(),
                    negativeMarksSnapshot = blueprint.defaultNegativeMarks.toPlainString(),
                    unattemptedMarksSnapshot = blueprint.unattemptedMarks.toPlainString(),
                    passingPercentageSnapshot = blueprint.passingPercentage?.toPlainString(),
                    allowPauseExitSnapshot = blueprint.allowPauseExit,
                    sectionLockedSnapshot = blueprint.sectionLocked,
                    authoritativeSourceSummarySnapshot = sourceSummary,
                    status = MockAttemptStatus.IN_PROGRESS,
                    currentQuestionIndex = 0,
                    startedAtEpochMs = nowEpoch,
                    startedElapsedRealtimeMs = nowElapsed,
                    startedBootCount = nowBoot,
                    deadlineEpochMs = deadlineEpoch,
                    lastKnownRemainingMs = durationMs,
                    lastUpdatedElapsedRealtimeMs = nowElapsed,
                    lastUpdatedEpochMs = nowEpoch,
                    submittedAtEpochMs = null,
                    timeUsedSeconds = 0,
                    clockAnomalyDetected = false,
                    clockAnomalyReason = null,
                    isDevelopmentSimulation = isDevSimulation,
                    rawScore = null,
                    maxScore = null,
                    percentageScore = null,
                    correctCount = 0,
                    incorrectCount = 0,
                    unansweredCount = allPickedIds.size,
                    createdAtEpochMs = nowEpoch,
                    ownerId = ownerId,
                    updatedAtEpochMs = nowEpoch,
                )

                val sectionEntities = selectedBySection.map { (section, _) ->
                    MockAttemptSectionEntity(
                        attemptId = attemptId,
                        sectionId = section.sectionId,
                        orderIndex = section.orderIndex,
                        title = section.title,
                        questionCount = section.questionCount,
                        positiveMarks = section.positiveMarks.toPlainString(),
                        negativeMarks = section.negativeMarks.toPlainString(),
                        unattemptedMarks = section.unattemptedMarks.toPlainString(),
                    )
                }

                val questionEntities = mutableListOf<MockAttemptQuestionEntity>()
                selectedBySection.forEach { (section, ids) ->
                    ids.forEach { qId ->
                        questionEntities += MockAttemptQuestionEntity(
                            attemptId = attemptId,
                            orderIndex = globalOrder++,
                            sectionIndex = section.orderIndex,
                            sectionTitle = section.title,
                            questionId = qId,
                        )
                    }
                }

                mockExamDao.createAttemptSnapshot(
                    attempt = attemptEntity,
                    sections = sectionEntities,
                    questions = questionEntities,
                )

                mockExamDao.getAttemptEntity(attemptId)?.toDomain()
                    ?: error("Failed to retrieve created mock attempt.")
            }
        }

    override suspend fun saveAnswer(
        attemptId: String,
        questionId: String,
        selectedOptionId: String,
        currentQuestionIndex: Int,
        answeringDurationDeltaMs: Long,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            val question = questionRepository.getQuestionById(questionId)
                ?: error("Question $questionId is not available.")
            require(question.options.any { it.optionId == selectedOptionId }) {
                "Invalid optionId $selectedOptionId for question $questionId."
            }

            database.withTransaction {
                val existingAttempt = mockExamDao.getAttemptEntity(attemptId)
                    ?: error("Mock attempt $attemptId not found.")
                val domainAttempt = existingAttempt.toDomain()
                if (domainAttempt.status.isTerminal) {
                    throw MockAttemptLockedException("Mock attempt has already been submitted.")
                }

                val recovery = getRemainingTimeUseCase(domainAttempt)
                if (recovery.isExpired) {
                    finalizeInsideTransaction(attemptId, isAutoSubmit = true)
                    throw MockAttemptLockedException("Examination time expired; attempt was auto-submitted.")
                }

                val nowEpoch = clock.nowEpochMs()
                val nowElapsed = clock.elapsedRealtimeMs()
                val existingAnswer = mockExamDao.getAttemptAnswer(attemptId, questionId)
                mockExamDao.upsertAttemptAnswer(
                    MockAttemptAnswerEntity(
                        attemptId = attemptId,
                        questionId = questionId,
                        selectedOptionId = selectedOptionId,
                        isMarkedForReview = existingAnswer?.isMarkedForReview ?: false,
                        visited = true,
                        answeringDurationMs = (existingAnswer?.answeringDurationMs ?: 0L) +
                            answeringDurationDeltaMs.coerceAtLeast(0L),
                        updatedAtEpochMs = nowEpoch,
                    ),
                )
                updateProgressAndClockInsideTransaction(
                    existing = existingAttempt,
                    recovery = recovery,
                    currentQuestionIndex = currentQuestionIndex,
                    nowEpoch = nowEpoch,
                    nowElapsed = nowElapsed,
                )
            }
        }
    }

    override suspend fun clearAnswer(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Unit> = withContext(dispatchers.io) {
        runCatching {
            database.withTransaction {
                val existingAttempt = mockExamDao.getAttemptEntity(attemptId)
                    ?: error("Mock attempt $attemptId not found.")
                val domainAttempt = existingAttempt.toDomain()
                if (domainAttempt.status.isTerminal) {
                    throw MockAttemptLockedException("Mock attempt has already been submitted.")
                }

                val recovery = getRemainingTimeUseCase(domainAttempt)
                if (recovery.isExpired) {
                    finalizeInsideTransaction(attemptId, isAutoSubmit = true)
                    throw MockAttemptLockedException("Examination time expired; attempt was auto-submitted.")
                }

                val nowEpoch = clock.nowEpochMs()
                val nowElapsed = clock.elapsedRealtimeMs()
                val existingAnswer = mockExamDao.getAttemptAnswer(attemptId, questionId)
                if (existingAnswer != null) {
                    mockExamDao.upsertAttemptAnswer(
                        existingAnswer.copy(
                            selectedOptionId = null,
                            visited = true,
                            updatedAtEpochMs = nowEpoch,
                        ),
                    )
                }
                updateProgressAndClockInsideTransaction(
                    existing = existingAttempt,
                    recovery = recovery,
                    currentQuestionIndex = currentQuestionIndex,
                    nowEpoch = nowEpoch,
                    nowElapsed = nowElapsed,
                )
            }
        }
    }

    override suspend fun toggleMarkForReview(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Boolean> = withContext(dispatchers.io) {
        runCatching {
            var newMarkedState = false
            database.withTransaction {
                val existingAttempt = mockExamDao.getAttemptEntity(attemptId)
                    ?: error("Mock attempt $attemptId not found.")
                val domainAttempt = existingAttempt.toDomain()
                if (domainAttempt.status.isTerminal) {
                    throw MockAttemptLockedException("Mock attempt has already been submitted.")
                }

                val recovery = getRemainingTimeUseCase(domainAttempt)
                if (recovery.isExpired) {
                    finalizeInsideTransaction(attemptId, isAutoSubmit = true)
                    throw MockAttemptLockedException("Examination time expired; attempt was auto-submitted.")
                }

                val nowEpoch = clock.nowEpochMs()
                val nowElapsed = clock.elapsedRealtimeMs()
                val existingAnswer = mockExamDao.getAttemptAnswer(attemptId, questionId)
                newMarkedState = !(existingAnswer?.isMarkedForReview ?: false)
                mockExamDao.upsertAttemptAnswer(
                    MockAttemptAnswerEntity(
                        attemptId = attemptId,
                        questionId = questionId,
                        selectedOptionId = existingAnswer?.selectedOptionId,
                        isMarkedForReview = newMarkedState,
                        visited = true,
                        answeringDurationMs = existingAnswer?.answeringDurationMs ?: 0L,
                        updatedAtEpochMs = nowEpoch,
                    ),
                )
                updateProgressAndClockInsideTransaction(
                    existing = existingAttempt,
                    recovery = recovery,
                    currentQuestionIndex = currentQuestionIndex,
                    nowEpoch = nowEpoch,
                    nowElapsed = nowElapsed,
                )
            }
            newMarkedState
        }
    }

    override suspend fun markQuestionVisited(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ) {
        withContext(dispatchers.io) {
            database.withTransaction {
                val existingAttempt = mockExamDao.getAttemptEntity(attemptId) ?: return@withTransaction
                val domainAttempt = existingAttempt.toDomain()
                if (domainAttempt.status.isTerminal) return@withTransaction

                val recovery = getRemainingTimeUseCase(domainAttempt)
                if (recovery.isExpired) {
                    finalizeInsideTransaction(attemptId, isAutoSubmit = true)
                    return@withTransaction
                }

                val nowEpoch = clock.nowEpochMs()
                val nowElapsed = clock.elapsedRealtimeMs()
                val existingAnswer = mockExamDao.getAttemptAnswer(attemptId, questionId)
                if (existingAnswer == null || !existingAnswer.visited) {
                    mockExamDao.upsertAttemptAnswer(
                        MockAttemptAnswerEntity(
                            attemptId = attemptId,
                            questionId = questionId,
                            selectedOptionId = existingAnswer?.selectedOptionId,
                            isMarkedForReview = existingAnswer?.isMarkedForReview ?: false,
                            visited = true,
                            answeringDurationMs = existingAnswer?.answeringDurationMs ?: 0L,
                            updatedAtEpochMs = nowEpoch,
                        ),
                    )
                }
                updateProgressAndClockInsideTransaction(
                    existing = existingAttempt,
                    recovery = recovery,
                    currentQuestionIndex = currentQuestionIndex,
                    nowEpoch = nowEpoch,
                    nowElapsed = nowElapsed,
                )
            }
        }
    }

    override suspend fun checkpointTimer(attemptId: String): Result<ClockRecoveryResult> =
        withContext(dispatchers.io) {
            runCatching {
                database.withTransaction {
                    val existing = mockExamDao.getAttemptEntity(attemptId)
                        ?: error("Mock attempt $attemptId not found.")
                    val domain = existing.toDomain()
                    val recovery = getRemainingTimeUseCase(domain)
                    if (!domain.status.isTerminal) {
                        if (recovery.isExpired) {
                            finalizeInsideTransaction(attemptId, isAutoSubmit = true)
                        } else {
                            updateProgressAndClockInsideTransaction(
                                existing = existing,
                                recovery = recovery,
                                currentQuestionIndex = existing.currentQuestionIndex,
                                nowEpoch = clock.nowEpochMs(),
                                nowElapsed = clock.elapsedRealtimeMs(),
                            )
                        }
                    }
                    recovery
                }
            }
        }

    override suspend fun submitAttempt(
        attemptId: String,
        isAutoSubmit: Boolean,
    ): Result<MockAttemptResult> = withContext(dispatchers.io) {
        runCatching {
            database.withTransaction {
                finalizeInsideTransaction(attemptId, isAutoSubmit)
            }
        }
    }

    override suspend fun finalizeExpiredActiveAttempts(): List<MockAttemptResult> =
        withContext(dispatchers.io) {
            val ownerId = currentOwnerId()
            val active = mockExamDao.getActiveAttempts(ownerId)
            val results = mutableListOf<MockAttemptResult>()
            active.forEach { entity ->
                val domain = entity.toDomain()
                val recovery = getRemainingTimeUseCase(domain)
                if (recovery.isExpired) {
                    submitAttempt(entity.attemptId, isAutoSubmit = true)
                        .onSuccess { results += it }
                }
            }
            results
        }

    private suspend fun updateProgressAndClockInsideTransaction(
        existing: MockExamAttemptEntity,
        recovery: ClockRecoveryResult,
        currentQuestionIndex: Int,
        nowEpoch: Long,
        nowElapsed: Long,
    ) {
        val safeIndex = currentQuestionIndex.coerceIn(
            0,
            (existing.totalQuestionsSnapshot - 1).coerceAtLeast(0),
        )
        val anomalyDetected = existing.clockAnomalyDetected ||
            recovery.anomalyType != ClockAnomalyType.NONE
        val anomalyReason = existing.clockAnomalyReason ?: recovery.anomalyReason
        mockExamDao.updateAttemptProgressAndTimer(
            attemptId = existing.attemptId,
            currentQuestionIndex = safeIndex,
            remainingMs = recovery.remainingMs,
            elapsedRealtimeMs = nowElapsed,
            epochMs = nowEpoch,
            timeUsedSeconds = maxOf(existing.timeUsedSeconds, recovery.elapsedUsedSeconds),
            clockAnomalyDetected = anomalyDetected,
            clockAnomalyReason = anomalyReason,
        )
    }

    private suspend fun finalizeInsideTransaction(
        attemptId: String,
        isAutoSubmit: Boolean,
    ): MockAttemptResult {
        val rel = mockExamDao.getAttemptWithRelations(attemptId)
            ?: error("Mock attempt $attemptId not found.")
        val detail = buildAttemptDetail(rel, emptySet())
        val attempt = detail.attempt

        if (attempt.status.isSubmitted) {
            return scoreUseCase(detail)
        }

        val nowEpoch = clock.nowEpochMs()
        val nowElapsed = clock.elapsedRealtimeMs()
        val recovery = getRemainingTimeUseCase(attempt)
        val finalStatus = if (isAutoSubmit || recovery.isExpired) {
            MockAttemptStatus.AUTO_SUBMITTED
        } else {
            MockAttemptStatus.SUBMITTED
        }

        val finalTimeUsed = if (finalStatus == MockAttemptStatus.AUTO_SUBMITTED) {
            attempt.durationSeconds
        } else {
            maxOf(attempt.timeUsedSeconds, recovery.elapsedUsedSeconds)
                .coerceIn(0, attempt.durationSeconds)
        }
        val finalRemainingMs = if (finalStatus == MockAttemptStatus.AUTO_SUBMITTED) 0L else recovery.remainingMs
        val anomalyDetected = attempt.clockAnomalyDetected ||
            recovery.anomalyType != ClockAnomalyType.NONE
        val anomalyReason = attempt.clockAnomalyReason ?: recovery.anomalyReason

        val updatedDetail = detail.copy(
            attempt = attempt.copy(
                status = finalStatus,
                timeUsedSeconds = finalTimeUsed,
                submittedAtEpochMs = nowEpoch,
                lastKnownRemainingMs = finalRemainingMs,
                clockAnomalyDetected = anomalyDetected,
                clockAnomalyReason = anomalyReason,
            ),
        )
        val result = scoreUseCase(updatedDetail)

        val updatedRows = mockExamDao.finalizeAttemptRow(
            attemptId = attemptId,
            finalStatus = finalStatus,
            submittedAtEpochMs = nowEpoch,
            remainingMs = finalRemainingMs,
            elapsedRealtimeMs = nowElapsed,
            timeUsedSeconds = finalTimeUsed,
            clockAnomalyDetected = anomalyDetected,
            clockAnomalyReason = anomalyReason,
            rawScore = result.netScore.toPlainString(),
            maxScore = result.maxScore.toPlainString(),
            percentageScore = result.overallPercentage.toPlainString(),
            correctCount = result.correctCount,
            incorrectCount = result.incorrectCount,
            unansweredCount = result.unansweredCount,
        )
        if (updatedRows > 0) {
            val attemptOwnerId = rel.attempt.ownerId
            val answeredInputs = detail.questions.mapNotNull { item ->
                val answer = item.answer ?: return@mapNotNull null
                val selectedOptionId = answer.selectedOptionId ?: return@mapNotNull null
                QuestionAttemptInput(
                    sourceType = AttemptSourceType.MOCK,
                    sourceId = attemptId,
                    question = item.question,
                    selectedOptionId = selectedOptionId,
                    answeringDurationMs = answer.answeringDurationMs,
                    answeredAtEpochMs = nowEpoch,
                    isMistakeRevision = false,
                    ownerIdOverride = attemptOwnerId,
                )
            }
            questionProgressRepository.recordAttemptsInsideTransaction(answeredInputs)
            val finalizedEntity = mockExamDao.getAttemptEntity(attemptId)
            if (finalizedEntity != null) {
                syncOutboxWriter?.enqueueMockAttempt(attemptOwnerId, finalizedEntity)
            }
        }
        return result
    }

    private suspend fun buildAttemptDetail(
        rel: MockAttemptWithRelations,
        bookmarkedIds: Set<String>,
    ): MockAttemptDetail {
        val orderedAttemptQuestions = rel.questions.sortedBy { it.orderIndex }
        val questionIds = orderedAttemptQuestions.map { it.questionId }
        val questionsById = questionRepository.getQuestionsByIds(questionIds)
            .associateBy { it.questionId }
        val answersByQuestionId = rel.answers.associate { it.questionId to it.toDomain() }

        val mappedQuestions = orderedAttemptQuestions.mapNotNull { aq ->
            val q = questionsById[aq.questionId] ?: return@mapNotNull null
            MockAttemptQuestion(
                orderIndex = aq.orderIndex,
                sectionIndex = aq.sectionIndex,
                sectionTitle = aq.sectionTitle,
                question = q,
                answer = answersByQuestionId[aq.questionId],
                isBookmarked = aq.questionId in bookmarkedIds,
            )
        }

        return MockAttemptDetail(
            attempt = rel.attempt.toDomain(),
            sections = rel.sections.sortedBy { it.orderIndex }.map { it.toDomain() },
            questions = mappedQuestions,
        )
    }
}
