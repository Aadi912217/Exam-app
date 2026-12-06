package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.common.AppClock
import com.azanahmed.cadreprep.core.common.AppDispatchers
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeReviewItem
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.PracticeSessionStatus
import com.azanahmed.cadreprep.core.model.QuestionReportReason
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

data class PracticeRunnerUiState(
    val isLoading: Boolean = true,
    val session: PracticeSession? = null,
    val items: List<PracticeReviewItem> = emptyList(),
    val currentIndex: Int = 0,
    val elapsedTimeMs: Long = 0L,
    val showFinishConfirmDialog: Boolean = false,
    val showExitConfirmDialog: Boolean = false,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
    val reportErrorMessage: String? = null,
    val isCompletingSession: Boolean = false,
) {
    val currentItem: PracticeReviewItem?
        get() = items.getOrNull(currentIndex)

    val answeredCount: Int
        get() = items.count { it.answer != null }

    val unansweredCount: Int
        get() = (items.size - answeredCount).coerceAtLeast(0)

    val isFeedbackRevealedForCurrent: Boolean
        get() {
            val currentSession = session ?: return false
            val item = currentItem ?: return false
            return currentSession.feedbackMode == FeedbackMode.IMMEDIATE && item.answer != null
        }
}

sealed interface PracticeRunnerEvent {
    data class SessionCompleted(val sessionId: String) : PracticeRunnerEvent
    data object ExitedForLater : PracticeRunnerEvent
    data class SnackbarMessage(val message: String) : PracticeRunnerEvent
}

class PracticeRunnerViewModel(
    private val sessionId: String,
    private val practiceRepository: PracticeRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val questionReportRepository: QuestionReportRepository,
    private val clock: AppClock,
    private val dispatchers: AppDispatchers,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PracticeRunnerUiState())
    val uiState: StateFlow<PracticeRunnerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<PracticeRunnerEvent>()
    val events: SharedFlow<PracticeRunnerEvent> = _events.asSharedFlow()

    private var indexInitialized = false
    private var baseAccumulatedMs = 0L
    private var activeSegmentStartMs = clock.nowEpochMs()
    private var questionEnteredAtMs = clock.nowEpochMs()
    private var timerPaused = false

    init {
        viewModelScope.launch {
            practiceRepository.observeSessionDetail(sessionId).collect { detail ->
                if (detail == null) {
                    _uiState.update { it.copy(isLoading = false, session = null, items = emptyList()) }
                    return@collect
                }
                if (!indexInitialized) {
                    indexInitialized = true
                    baseAccumulatedMs = detail.session.accumulatedTimeMs
                    activeSegmentStartMs = clock.nowEpochMs()
                    questionEnteredAtMs = clock.nowEpochMs()
                    val safeIndex = detail.session.currentQuestionIndex
                        .coerceIn(0, (detail.items.size - 1).coerceAtLeast(0))
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            session = detail.session,
                            items = detail.items,
                            currentIndex = safeIndex,
                            elapsedTimeMs = baseAccumulatedMs,
                        )
                    }
                } else {
                    _uiState.update { state ->
                        state.copy(
                            isLoading = false,
                            session = detail.session,
                            items = detail.items,
                            currentIndex = state.currentIndex
                                .coerceIn(0, (detail.items.size - 1).coerceAtLeast(0)),
                        )
                    }
                }
            }
        }

        viewModelScope.launch(dispatchers.default) {
            while (isActive) {
                delay(1_000L)
                val session = _uiState.value.session
                if (!timerPaused && session != null && session.status == PracticeSessionStatus.IN_PROGRESS) {
                    val elapsed = currentElapsedMs()
                    _uiState.update { current ->
                        if (current.elapsedTimeMs == elapsed) current else current.copy(elapsedTimeMs = elapsed)
                    }
                }
            }
        }
    }

    fun selectOption(optionId: String) {
        val state = _uiState.value
        val session = state.session ?: return
        val item = state.currentItem ?: return
        if (session.status != PracticeSessionStatus.IN_PROGRESS) return
        if (session.feedbackMode == FeedbackMode.IMMEDIATE && item.answer != null) return

        val now = clock.nowEpochMs()
        val answerDuration = (now - questionEnteredAtMs).coerceAtLeast(500L)
        val elapsed = currentElapsedMs()

        viewModelScope.launch {
            practiceRepository.saveAnswer(
                sessionId = sessionId,
                questionId = item.question.questionId,
                selectedOptionId = optionId,
                answeringDurationMs = answerDuration,
                currentQuestionIndex = state.currentIndex,
                accumulatedTimeMs = elapsed,
            )
        }
    }

    fun clearCurrentAnswer() {
        val state = _uiState.value
        val session = state.session ?: return
        val item = state.currentItem ?: return
        if (session.status != PracticeSessionStatus.IN_PROGRESS) return
        if (session.feedbackMode != FeedbackMode.CHECK_AT_END || item.answer == null) return

        val elapsed = currentElapsedMs()
        viewModelScope.launch {
            practiceRepository.clearAnswer(
                sessionId = sessionId,
                questionId = item.question.questionId,
                currentQuestionIndex = state.currentIndex,
                accumulatedTimeMs = elapsed,
            )
        }
    }

    fun nextQuestion() {
        val state = _uiState.value
        if (state.currentIndex >= state.items.lastIndex) return
        moveToIndex(state.currentIndex + 1)
    }

    fun previousQuestion() {
        val state = _uiState.value
        if (state.currentIndex <= 0) return
        moveToIndex(state.currentIndex - 1)
    }

    private fun moveToIndex(targetIndex: Int) {
        val elapsed = currentElapsedMs()
        questionEnteredAtMs = clock.nowEpochMs()
        _uiState.update { it.copy(currentIndex = targetIndex, elapsedTimeMs = elapsed) }
        viewModelScope.launch {
            practiceRepository.updateSessionProgress(
                sessionId = sessionId,
                currentQuestionIndex = targetIndex,
                accumulatedTimeMs = elapsed,
            )
        }
    }

    fun toggleBookmarkCurrent() {
        val item = _uiState.value.currentItem ?: return
        viewModelScope.launch {
            val isNowBookmarked = bookmarkRepository.toggleBookmark(item.question.questionId)
            _events.emit(
                PracticeRunnerEvent.SnackbarMessage(
                    if (isNowBookmarked) "Question bookmarked" else "Bookmark removed",
                ),
            )
        }
    }

    fun onFinishRequested() {
        val state = _uiState.value
        if (state.unansweredCount > 0) {
            _uiState.update { it.copy(showFinishConfirmDialog = true) }
        } else {
            confirmFinishSession()
        }
    }

    fun dismissFinishConfirmDialog() {
        _uiState.update { it.copy(showFinishConfirmDialog = false) }
    }

    fun confirmFinishSession() {
        val state = _uiState.value
        if (state.isCompletingSession) return
        val elapsed = currentElapsedMs()
        timerPaused = true
        baseAccumulatedMs = elapsed
        _uiState.update {
            it.copy(
                showFinishConfirmDialog = false,
                isCompletingSession = true,
                elapsedTimeMs = elapsed,
            )
        }
        viewModelScope.launch {
            practiceRepository.completeSession(sessionId, elapsed)
                .onSuccess {
                    _events.emit(PracticeRunnerEvent.SessionCompleted(sessionId))
                }
                .onFailure {
                    timerPaused = false
                    activeSegmentStartMs = clock.nowEpochMs()
                    _uiState.update { it.copy(isCompletingSession = false) }
                    _events.emit(
                        PracticeRunnerEvent.SnackbarMessage(
                            "Could not finish session. Please try again.",
                        ),
                    )
                }
        }
    }

    fun onExitRequested() {
        _uiState.update { it.copy(showExitConfirmDialog = true) }
    }

    fun dismissExitConfirmDialog() {
        _uiState.update { it.copy(showExitConfirmDialog = false) }
    }

    fun confirmPauseAndExit() {
        val elapsed = currentElapsedMs()
        timerPaused = true
        baseAccumulatedMs = elapsed
        val index = _uiState.value.currentIndex
        _uiState.update { it.copy(showExitConfirmDialog = false, elapsedTimeMs = elapsed) }
        viewModelScope.launch {
            practiceRepository.updateSessionProgress(
                sessionId = sessionId,
                currentQuestionIndex = index,
                accumulatedTimeMs = elapsed,
            )
            _events.emit(PracticeRunnerEvent.ExitedForLater)
        }
    }

    fun openReportDialog() {
        _uiState.update {
            it.copy(
                showReportDialog = true,
                reportErrorMessage = null,
            )
        }
    }

    fun dismissReportDialog() {
        _uiState.update {
            it.copy(
                showReportDialog = false,
                reportErrorMessage = null,
            )
        }
    }

    fun submitQuestionReport(reason: QuestionReportReason, details: String) {
        val item = _uiState.value.currentItem ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingReport = true, reportErrorMessage = null) }
            val result = questionReportRepository.submitReport(
                questionId = item.question.questionId,
                contentVersion = item.question.contentVersion,
                reason = reason,
                details = details,
            )
            result
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isSubmittingReport = false,
                            showReportDialog = false,
                            reportErrorMessage = null,
                        )
                    }
                    _events.emit(
                        PracticeRunnerEvent.SnackbarMessage(
                            "Report saved locally in your review queue.",
                        ),
                    )
                }
                .onFailure { throwable ->
                    _uiState.update {
                        it.copy(
                            isSubmittingReport = false,
                            reportErrorMessage = throwable.message ?: "Unable to submit report.",
                        )
                    }
                }
        }
    }

    fun onLifecyclePaused() {
        if (timerPaused) return
        val elapsed = currentElapsedMs()
        baseAccumulatedMs = elapsed
        timerPaused = true
        val index = _uiState.value.currentIndex
        val session = _uiState.value.session
        if (session != null && session.status == PracticeSessionStatus.IN_PROGRESS) {
            viewModelScope.launch {
                practiceRepository.updateSessionProgress(
                    sessionId = sessionId,
                    currentQuestionIndex = index,
                    accumulatedTimeMs = elapsed,
                )
            }
        }
    }

    fun onLifecycleResumed() {
        if (!timerPaused) return
        activeSegmentStartMs = clock.nowEpochMs()
        timerPaused = false
    }

    private fun currentElapsedMs(): Long {
        if (timerPaused) return baseAccumulatedMs
        val delta = (clock.nowEpochMs() - activeSegmentStartMs).coerceAtLeast(0L)
        return baseAccumulatedMs + delta
    }

    companion object {
        fun provideFactory(
            sessionId: String,
            practiceRepository: PracticeRepository,
            bookmarkRepository: BookmarkRepository,
            questionReportRepository: QuestionReportRepository,
            clock: AppClock,
            dispatchers: AppDispatchers,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PracticeRunnerViewModel(
                    sessionId = sessionId,
                    practiceRepository = practiceRepository,
                    bookmarkRepository = bookmarkRepository,
                    questionReportRepository = questionReportRepository,
                    clock = clock,
                    dispatchers = dispatchers,
                ) as T
        }
    }
}
