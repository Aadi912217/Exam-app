package com.azanahmed.cadreprep.feature.mockexam.domain

import kotlinx.coroutines.flow.Flow

interface MockBlueprintRepository {
    val isDebugContentAllowed: Boolean

    fun observePublishedBlueprints(): Flow<List<MockExamBlueprint>>
    suspend fun getPublishedBlueprints(): List<MockExamBlueprint>
    suspend fun getBlueprintById(blueprintId: String): MockExamBlueprint?
    suspend fun saveCustomBlueprint(config: CustomMockConfig): Result<MockExamBlueprint>
    fun observeEligibleQuestionCountForCustom(config: CustomMockConfig): Flow<Int>
    suspend fun getEligibleQuestionCountForCustom(config: CustomMockConfig): Int
}

interface MockAttemptRepository {
    fun observeActiveInProgressAttempt(): Flow<MockExamAttempt?>
    fun observeLatestSubmittedAttempt(): Flow<MockExamAttempt?>
    fun observeAllAttempts(): Flow<List<MockExamAttempt>>
    fun observeAttemptDetail(attemptId: String): Flow<MockAttemptDetail?>

    suspend fun createAndStartAttemptFromBlueprint(blueprintId: String): Result<MockExamAttempt>
    suspend fun saveAnswer(
        attemptId: String,
        questionId: String,
        selectedOptionId: String,
        currentQuestionIndex: Int,
        answeringDurationDeltaMs: Long,
    ): Result<Unit>

    suspend fun clearAnswer(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Unit>

    suspend fun toggleMarkForReview(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    ): Result<Boolean>

    suspend fun markQuestionVisited(
        attemptId: String,
        questionId: String,
        currentQuestionIndex: Int,
    )

    suspend fun checkpointTimer(attemptId: String): Result<ClockRecoveryResult>

    suspend fun submitAttempt(
        attemptId: String,
        isAutoSubmit: Boolean,
    ): Result<MockAttemptResult>

    suspend fun finalizeExpiredActiveAttempts(): List<MockAttemptResult>
}
