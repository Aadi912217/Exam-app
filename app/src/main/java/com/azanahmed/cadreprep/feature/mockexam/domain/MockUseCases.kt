package com.azanahmed.cadreprep.feature.mockexam.domain

class StartMockAttemptUseCase(
    private val blueprintRepository: MockBlueprintRepository,
    private val attemptRepository: MockAttemptRepository,
) {
    suspend fun startBlueprint(blueprintId: String): Result<MockExamAttempt> =
        attemptRepository.createAndStartAttemptFromBlueprint(blueprintId)

    suspend fun startCustomSimulation(config: CustomMockConfig): Result<MockExamAttempt> {
        val createdBlueprint = blueprintRepository.saveCustomBlueprint(config)
            .getOrElse { return Result.failure(it) }
        return attemptRepository.createAndStartAttemptFromBlueprint(createdBlueprint.blueprintId)
    }
}

class SaveMockAnswerUseCase(
    private val attemptRepository: MockAttemptRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        questionId: String,
        selectedOptionId: String,
        currentQuestionIndex: Int,
        answeringDurationDeltaMs: Long = 0L,
    ): Result<Unit> = attemptRepository.saveAnswer(
        attemptId = attemptId,
        questionId = questionId,
        selectedOptionId = selectedOptionId,
        currentQuestionIndex = currentQuestionIndex,
        answeringDurationDeltaMs = answeringDurationDeltaMs,
    )
}

class ClearMockAnswerUseCase(
    private val attemptRepository: MockAttemptRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Unit> = attemptRepository.clearAnswer(
        attemptId = attemptId,
        questionId = questionId,
        currentQuestionIndex = currentQuestionIndex,
    )
}

class ToggleMarkForReviewUseCase(
    private val attemptRepository: MockAttemptRepository,
) {
    suspend operator fun invoke(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Boolean> = attemptRepository.toggleMarkForReview(
        attemptId = attemptId,
        questionId = questionId,
        currentQuestionIndex = currentQuestionIndex,
    )
}

class SubmitMockAttemptUseCase(
    private val attemptRepository: MockAttemptRepository,
) {
    suspend operator fun invoke(attemptId: String): Result<MockAttemptResult> =
        attemptRepository.submitAttempt(attemptId = attemptId, isAutoSubmit = false)
}

class AutoSubmitExpiredAttemptUseCase(
    private val attemptRepository: MockAttemptRepository,
) {
    suspend operator fun invoke(attemptId: String): Result<MockAttemptResult> =
        attemptRepository.submitAttempt(attemptId = attemptId, isAutoSubmit = true)

    suspend fun sweepExpiredAttempts(): List<MockAttemptResult> =
        attemptRepository.finalizeExpiredActiveAttempts()
}

class RestoreActiveMockAttemptUseCase(
    private val attemptRepository: MockAttemptRepository,
    private val getRemainingTimeUseCase: GetRemainingTimeUseCase,
) {
    suspend fun checkAndSweepIfExpired(attempt: MockExamAttempt?): MockExamAttempt? {
        if (attempt == null) return null
        if (attempt.status.isTerminal) return null
        val recovery = getRemainingTimeUseCase(attempt)
        if (recovery.isExpired) {
            attemptRepository.submitAttempt(attempt.attemptId, isAutoSubmit = true)
            return null
        }
        return attempt
    }
}
