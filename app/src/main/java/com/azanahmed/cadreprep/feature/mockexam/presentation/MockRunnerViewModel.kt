package com.azanahmed.cadreprep.feature.mockexam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.feature.mockexam.domain.AutoSubmitExpiredAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.ClearMockAnswerUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.ClockAnomalyType
import com.azanahmed.cadreprep.feature.mockexam.domain.GetRemainingTimeUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptSection
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState
import com.azanahmed.cadreprep.feature.mockexam.domain.SaveMockAnswerUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.SubmitMockAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.ToggleMarkForReviewUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class MockRunnerUiState(
    val isLoading: Boolean = true,
    val attempt: MockExamAttempt? = null,
    val sections: List<MockAttemptSection> = emptyList(),
    val questions: List<MockAttemptQuestion> = emptyList(),
    val currentIndex: Int = 0,
    val remainingMs: Long = 0L,
    val clockAnomalyWarning: String? = null,
    val showPaletteSheet: Boolean = false,
    val paletteSectionFilter: Int? = null,
    val showExitDialog: Boolean = false,
    val showSubmitDialog: Boolean = false,
    val isSubmitting: Boolean = false,
) {
    val currentQuestion: MockAttemptQuestion?
        get() = questions.getOrNull(currentIndex)

    val answeredCount: Int
        get() = questions.count { it.answer?.selectedOptionId != null }

    val unansweredCount: Int
        get() = (questions.size - answeredCount).coerceAtLeast(0)

    val markedCount: Int
        get() = questions.count { it.paletteState == MockPaletteState.MARKED }

    val answeredAndMarkedCount: Int
        get() = questions.count { it.paletteState == MockPaletteState.ANSWERED_AND_MARKED }

    val unvisitedCount: Int
        get() = questions.count { it.paletteState == MockPaletteState.UNVISITED }

    val totalMarkedForReviewCount: Int
        get() = markedCount + answeredAndMarkedCount
}

sealed interface MockRunnerEvent {
    data class AttemptFinalized(val attemptId: String, val isAutoSubmitted: Boolean) : MockRunnerEvent
    data object ExitedForLater : MockRunnerEvent
    data class SnackbarMessage(val message: String) : MockRunnerEvent
}

class MockRunnerViewModel(
    private val attemptId: String,
    private val attemptRepository: MockAttemptRepository,
    private val getRemainingTimeUseCase: GetRemainingTimeUseCase,
    private val saveMockAnswerUseCase: SaveMockAnswerUseCase,
    private val clearMockAnswerUseCase: ClearMockAnswerUseCase,
    private val toggleMarkForReviewUseCase: ToggleMarkForReviewUseCase,
    private val submitMockAttemptUseCase: SubmitMockAttemptUseCase,
    private val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MockRunnerUiState())
    val uiState: StateFlow<MockRunnerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MockRunnerEvent>()
    val events: SharedFlow<MockRunnerEvent> = _events.asSharedFlow()

    private var indexInitialized = false
    private var finalizationEmitted = false
    private var tickerJob: Job? = null
    private var questionEnteredAtEpochMs: Long = clock.nowEpochMs()
    private var tickCountSinceCheckpoint: Int = 0

    init {
        viewModelScope.launch {
            attemptRepository.observeAttemptDetail(attemptId).collect { detail ->
                if (detail == null) {
                    _uiState.update { it.copy(isLoading = false, attempt = null, questions = emptyList()) }
                    return@collect
                }
                val attempt = detail.attempt
                if (attempt.status.isSubmitted) {
                    stopTicker()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            attempt = attempt,
                            sections = detail.sections,
                            questions = detail.questions,
                            remainingMs = 0L,
                            isSubmitting = false,
                        )
                    }
                    emitFinalizedOnce(isAutoSubmitted = attempt.status.name == "AUTO_SUBMITTED")
                    return@collect
                }

                val recovery = getRemainingTimeUseCase(attempt)
                if (recovery.isExpired) {
                    triggerAutoSubmit()
                    return@collect
                }

                if (!indexInitialized) {
                    indexInitialized = true
                    questionEnteredAtEpochMs = clock.nowEpochMs()
                    val safeIndex = attempt.currentQuestionIndex
                        .coerceIn(0, (detail.questions.size - 1).coerceAtLeast(0))
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            attempt = attempt,
                            sections = detail.sections,
                            questions = detail.questions,
                            currentIndex = safeIndex,
                            remainingMs = recovery.remainingMs,
                            clockAnomalyWarning = recovery.anomalyReason ?: attempt.clockAnomalyReason,
                        )
                    }
                    detail.questions.getOrNull(safeIndex)?.let { qItem ->
                        viewModelScope.launch {
                            attemptRepository.markQuestionVisited(
                                attemptId = attemptId,
                                questionId = qItem.question.questionId,
                                currentQuestionIndex = safeIndex,
                            )
                        }
                    }
                    startTicker()
                } else {
                    _uiState.update { state ->
                        val clamped = state.currentIndex
                            .coerceIn(0, (detail.questions.size - 1).coerceAtLeast(0))
                        state.copy(
                            isLoading = false,
                            attempt = attempt,
                            sections = detail.sections,
                            questions = detail.questions,
                            currentIndex = clamped,
                            remainingMs = recovery.remainingMs,
                            clockAnomalyWarning = state.clockAnomalyWarning
                                ?: recovery.anomalyReason
                                ?: attempt.clockAnomalyReason,
                        )
                    }
                }
            }
        }
    }

    fun onLifecycleResumed() {
        val attempt = _uiState.value.attempt ?: return
        if (attempt.status.isTerminal) return
        val recovery = getRemainingTimeUseCase(attempt)
        _uiState.update {
            it.copy(
                remainingMs = recovery.remainingMs,
                clockAnomalyWarning = it.clockAnomalyWarning ?: recovery.anomalyReason,
            )
        }
        if (recovery.isExpired) {
            triggerAutoSubmit()
        } else {
            startTicker()
        }
    }

    fun onLifecyclePaused() {
        stopTicker()
        val attempt = _uiState.value.attempt ?: return
        if (attempt.status.isTerminal) return
        viewModelScope.launch {
            attemptRepository.checkpointTimer(attemptId)
        }
    }

    fun refreshTimerCheck() {
        val attempt = _uiState.value.attempt ?: return
        if (attempt.status.isTerminal) return
        val recovery = getRemainingTimeUseCase(attempt)
        _uiState.update {
            it.copy(
                remainingMs = recovery.remainingMs,
                clockAnomalyWarning = if (recovery.anomalyType != ClockAnomalyType.NONE) {
                    recovery.anomalyReason
                } else {
                    it.clockAnomalyWarning
                },
            )
        }
        if (recovery.isExpired) {
            triggerAutoSubmit()
        }
    }

    fun selectOption(optionId: String) {
        val state = _uiState.value
        val attempt = state.attempt ?: return
        val current = state.currentQuestion ?: return
        if (attempt.status.isTerminal || state.isSubmitting) return

        val now = clock.nowEpochMs()
        val delta = (now - questionEnteredAtEpochMs).coerceAtLeast(0L)
        questionEnteredAtEpochMs = now

        viewModelScope.launch {
            saveMockAnswerUseCase(
                attemptId = attemptId,
                questionId = current.question.questionId,
                selectedOptionId = optionId,
                currentQuestionIndex = state.currentIndex,
                answeringDurationDeltaMs = delta,
            ).onFailure { error ->
                if (_uiState.value.attempt?.status?.isSubmitted == true) {
                    emitFinalizedOnce(isAutoSubmitted = true)
                } else {
                    _events.emit(MockRunnerEvent.SnackbarMessage(error.message ?: "Unable to save answer."))
                }
            }
        }
    }

    fun clearCurrentAnswer() {
        val state = _uiState.value
        val attempt = state.attempt ?: return
        val current = state.currentQuestion ?: return
        if (attempt.status.isTerminal || state.isSubmitting) return

        viewModelScope.launch {
            clearMockAnswerUseCase(
                attemptId = attemptId,
                questionId = current.question.questionId,
                currentQuestionIndex = state.currentIndex,
            )
        }
    }

    fun toggleMarkForReview() {
        val state = _uiState.value
        val attempt = state.attempt ?: return
        val current = state.currentQuestion ?: return
        if (attempt.status.isTerminal || state.isSubmitting) return

        viewModelScope.launch {
            toggleMarkForReviewUseCase(
                attemptId = attemptId,
                questionId = current.question.questionId,
                currentQuestionIndex = state.currentIndex,
            )
        }
    }

    fun previousQuestion() {
        val current = _uiState.value.currentIndex
        if (current > 0) {
            jumpToQuestion(current - 1)
        }
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.currentIndex < state.questions.lastIndex) {
            jumpToQuestion(state.currentIndex + 1)
        }
    }

    fun jumpToQuestion(targetIndex: Int) {
        val state = _uiState.value
        val attempt = state.attempt ?: return
        if (targetIndex !in state.questions.indices) return
        if (attempt.sectionLocked) {
            val currentSection = state.currentQuestion?.sectionIndex
            val targetSection = state.questions[targetIndex].sectionIndex
            if (currentSection != null && targetSection != currentSection && targetIndex < state.currentIndex) {
                viewModelScope.launch {
                    _events.emit(
                        MockRunnerEvent.SnackbarMessage(
                            "Section lock is enabled for this blueprint; previous sections cannot be reopened.",
                        ),
                    )
                }
                return
            }
        }

        questionEnteredAtEpochMs = clock.nowEpochMs()
        _uiState.update { it.copy(currentIndex = targetIndex, showPaletteSheet = false) }
        val targetQ = state.questions[targetIndex]
        viewModelScope.launch {
            attemptRepository.markQuestionVisited(
                attemptId = attemptId,
                questionId = targetQ.question.questionId,
                currentQuestionIndex = targetIndex,
            )
        }
    }

    fun openPalette() {
        _uiState.update { it.copy(showPaletteSheet = true) }
    }

    fun dismissPalette() {
        _uiState.update { it.copy(showPaletteSheet = false) }
    }

    fun selectPaletteSectionFilter(sectionIndex: Int?) {
        _uiState.update { it.copy(paletteSectionFilter = sectionIndex) }
    }

    fun requestExit() {
        _uiState.update { it.copy(showExitDialog = true) }
    }

    fun dismissExitDialog() {
        _uiState.update { it.copy(showExitDialog = false) }
    }

    fun confirmExitForLater() {
        val attempt = _uiState.value.attempt
        _uiState.update { it.copy(showExitDialog = false) }
        if (attempt != null && !attempt.allowPauseExit) {
            requestSubmit()
            return
        }
        stopTicker()
        viewModelScope.launch {
            attemptRepository.checkpointTimer(attemptId)
            _events.emit(MockRunnerEvent.ExitedForLater)
        }
    }

    fun requestSubmit() {
        _uiState.update { it.copy(showSubmitDialog = true) }
    }

    fun dismissSubmitDialog() {
        _uiState.update { it.copy(showSubmitDialog = false) }
    }

    fun confirmSubmit() {
        if (_uiState.value.isSubmitting) return
        stopTicker()
        _uiState.update { it.copy(showSubmitDialog = false, isSubmitting = true) }
        viewModelScope.launch {
            submitMockAttemptUseCase(attemptId)
                .onSuccess { result ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    emitFinalizedOnce(isAutoSubmitted = result.status.name == "AUTO_SUBMITTED")
                }
                .onFailure { error ->
                    _uiState.update { it.copy(isSubmitting = false) }
                    _events.emit(MockRunnerEvent.SnackbarMessage(error.message ?: "Unable to submit attempt."))
                }
        }
    }

    private fun triggerAutoSubmit() {
        if (_uiState.value.isSubmitting || finalizationEmitted) return
        stopTicker()
        _uiState.update { it.copy(remainingMs = 0L, isSubmitting = true, showSubmitDialog = false, showExitDialog = false) }
        viewModelScope.launch {
            autoSubmitExpiredAttemptUseCase(attemptId)
                .onSuccess {
                    _uiState.update { it.copy(isSubmitting = false) }
                    emitFinalizedOnce(isAutoSubmitted = true)
                }
                .onFailure {
                    _uiState.update { it.copy(isSubmitting = false) }
                }
        }
    }

    private suspend fun emitFinalizedOnce(isAutoSubmitted: Boolean) {
        if (!finalizationEmitted) {
            finalizationEmitted = true
            _events.emit(MockRunnerEvent.AttemptFinalized(attemptId, isAutoSubmitted))
        }
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch(dispatchers.default) {
            while (isActive) {
                delay(1_000L)
                val attempt = _uiState.value.attempt ?: continue
                if (attempt.status.isTerminal) break
                val recovery = getRemainingTimeUseCase(attempt)
                _uiState.update {
                    it.copy(
                        remainingMs = recovery.remainingMs,
                        clockAnomalyWarning = it.clockAnomalyWarning ?: recovery.anomalyReason,
                    )
                }
                if (recovery.isExpired) {
                    triggerAutoSubmit()
                    break
                }
                tickCountSinceCheckpoint++
                if (tickCountSinceCheckpoint >= 5) {
                    tickCountSinceCheckpoint = 0
                    attemptRepository.checkpointTimer(attemptId)
                }
            }
        }
    }

    private fun stopTicker() {
        tickerJob?.cancel()
        tickerJob = null
    }

    override fun onCleared() {
        stopTicker()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            attemptId: String,
            attemptRepository: MockAttemptRepository,
            getRemainingTimeUseCase: GetRemainingTimeUseCase,
            saveMockAnswerUseCase: SaveMockAnswerUseCase,
            clearMockAnswerUseCase: ClearMockAnswerUseCase,
            toggleMarkForReviewUseCase: ToggleMarkForReviewUseCase,
            submitMockAttemptUseCase: SubmitMockAttemptUseCase,
            autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
            clock: AppClock,
            dispatchers: AppDispatchers,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockRunnerViewModel(
                    attemptId = attemptId,
                    attemptRepository = attemptRepository,
                    getRemainingTimeUseCase = getRemainingTimeUseCase,
                    saveMockAnswerUseCase = saveMockAnswerUseCase,
                    clearMockAnswerUseCase = clearMockAnswerUseCase,
                    toggleMarkForReviewUseCase = toggleMarkForReviewUseCase,
                    submitMockAttemptUseCase = submitMockAttemptUseCase,
                    autoSubmitExpiredAttemptUseCase = autoSubmitExpiredAttemptUseCase,
                    clock = clock,
                    dispatchers = dispatchers,
                ) as T
        }
    }
}
