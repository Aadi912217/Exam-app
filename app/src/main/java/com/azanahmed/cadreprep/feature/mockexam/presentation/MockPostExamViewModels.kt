package com.azanahmed.cadreprep.feature.mockexam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.DuplicateQuestionReportException
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import com.azanahmed.cadreprep.feature.mockexam.domain.AutoSubmitExpiredAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptDetail
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptResult
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState
import com.azanahmed.cadreprep.feature.mockexam.domain.MockReviewFilter
import com.azanahmed.cadreprep.feature.mockexam.domain.ScoreMockAttemptUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MockResultUiState(
    val isLoading: Boolean = true,
    val attempt: MockExamAttempt? = null,
    val result: MockAttemptResult? = null,
    val authority: ExaminationAuthority? = null,
)

class MockResultViewModel(
    attemptId: String,
    attemptRepository: MockAttemptRepository,
    directoryRepository: DirectoryRepository,
    scoreMockAttemptUseCase: ScoreMockAttemptUseCase,
) : ViewModel() {

    val uiState: StateFlow<MockResultUiState> = combine(
        attemptRepository.observeAttemptDetail(attemptId),
        directoryRepository.observeAllAuthorities(),
    ) { detail, authorities ->
        if (detail == null) {
            MockResultUiState(isLoading = false)
        } else {
            val result = scoreMockAttemptUseCase(detail)
            val authority = detail.attempt.authorityId?.let { authId ->
                authorities.firstOrNull { it.id == authId }
            }
            MockResultUiState(
                isLoading = false,
                attempt = detail.attempt,
                result = result,
                authority = authority,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MockResultUiState(isLoading = true),
    )

    companion object {
        fun provideFactory(
            attemptId: String,
            attemptRepository: MockAttemptRepository,
            directoryRepository: DirectoryRepository,
            scoreMockAttemptUseCase: ScoreMockAttemptUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockResultViewModel(
                    attemptId = attemptId,
                    attemptRepository = attemptRepository,
                    directoryRepository = directoryRepository,
                    scoreMockAttemptUseCase = scoreMockAttemptUseCase,
                ) as T
        }
    }
}

data class MockReviewUiState(
    val isLoading: Boolean = true,
    val detail: MockAttemptDetail? = null,
    val selectedFilter: MockReviewFilter = MockReviewFilter.ALL,
    val filteredQuestions: List<MockAttemptQuestion> = emptyList(),
    val reportingQuestion: MockAttemptQuestion? = null,
    val isSubmittingReport: Boolean = false,
    val reportErrorMessage: String? = null,
)

sealed interface MockReviewEvent {
    data class SnackbarMessage(val message: String) : MockReviewEvent
}

class MockReviewViewModel(
    attemptId: String,
    attemptRepository: MockAttemptRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val questionReportRepository: QuestionReportRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(MockReviewFilter.ALL)
    private val reportingQuestion = MutableStateFlow<MockAttemptQuestion?>(null)
    private val reportState = MutableStateFlow(Pair(false, null as String?))

    private val _events = MutableSharedFlow<MockReviewEvent>()
    val events: SharedFlow<MockReviewEvent> = _events.asSharedFlow()

    val uiState: StateFlow<MockReviewUiState> = combine(
        attemptRepository.observeAttemptDetail(attemptId),
        selectedFilter,
        reportingQuestion,
        reportState,
    ) { detail, filter, reportTarget, rState ->
        val items = detail?.questions.orEmpty()
        val filtered = when (filter) {
            MockReviewFilter.ALL -> items
            MockReviewFilter.CORRECT -> items.filter {
                val sel = it.answer?.selectedOptionId
                sel != null && sel == it.question.correctOptionId
            }
            MockReviewFilter.INCORRECT -> items.filter {
                val sel = it.answer?.selectedOptionId
                sel != null && sel != it.question.correctOptionId
            }
            MockReviewFilter.UNANSWERED -> items.filter { it.answer?.selectedOptionId == null }
            MockReviewFilter.MARKED -> items.filter {
                it.paletteState == MockPaletteState.MARKED ||
                    it.paletteState == MockPaletteState.ANSWERED_AND_MARKED
            }
        }
        MockReviewUiState(
            isLoading = false,
            detail = detail,
            selectedFilter = filter,
            filteredQuestions = filtered,
            reportingQuestion = reportTarget,
            isSubmittingReport = rState.first,
            reportErrorMessage = rState.second,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MockReviewUiState(isLoading = true),
    )

    fun selectFilter(filter: MockReviewFilter) {
        selectedFilter.value = filter
    }

    fun toggleBookmark(questionId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(questionId)
        }
    }

    fun openReportDialog(item: MockAttemptQuestion) {
        reportingQuestion.value = item
        reportState.value = false to null
    }

    fun dismissReportDialog() {
        if (reportState.value.first) return
        reportingQuestion.value = null
        reportState.value = false to null
    }

    fun submitReport(reason: QuestionReportReason, details: String) {
        val target = reportingQuestion.value ?: return
        viewModelScope.launch {
            reportState.value = true to null
            questionReportRepository.submitReport(
                questionId = target.question.questionId,
                contentVersion = target.question.contentVersion,
                reason = reason,
                details = details,
            ).onSuccess {
                reportState.value = false to null
                reportingQuestion.value = null
                _events.emit(MockReviewEvent.SnackbarMessage("Report saved locally for review."))
            }.onFailure { error ->
                val message = when (error) {
                    is DuplicateQuestionReportException -> error.message
                    else -> error.message ?: "Unable to save report."
                }
                reportState.value = false to message
            }
        }
    }

    companion object {
        fun provideFactory(
            attemptId: String,
            attemptRepository: MockAttemptRepository,
            bookmarkRepository: BookmarkRepository,
            questionReportRepository: QuestionReportRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockReviewViewModel(
                    attemptId = attemptId,
                    attemptRepository = attemptRepository,
                    bookmarkRepository = bookmarkRepository,
                    questionReportRepository = questionReportRepository,
                ) as T
        }
    }
}

data class MockHistoryUiState(
    val isLoading: Boolean = true,
    val resumableAttempts: List<MockExamAttempt> = emptyList(),
    val completedAttempts: List<MockExamAttempt> = emptyList(),
)

class MockHistoryViewModel(
    attemptRepository: MockAttemptRepository,
    autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
) : ViewModel() {

    val uiState: StateFlow<MockHistoryUiState> = combine(
        flow {
            autoSubmitExpiredAttemptUseCase.sweepExpiredAttempts()
            emit(true)
        },
        attemptRepository.observeAllAttempts(),
    ) { _, attempts ->
        MockHistoryUiState(
            isLoading = false,
            resumableAttempts = attempts.filter { !it.status.isTerminal },
            completedAttempts = attempts.filter { it.status.isSubmitted },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MockHistoryUiState(isLoading = true),
    )

    companion object {
        fun provideFactory(
            attemptRepository: MockAttemptRepository,
            autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockHistoryViewModel(
                    attemptRepository = attemptRepository,
                    autoSubmitExpiredAttemptUseCase = autoSubmitExpiredAttemptUseCase,
                ) as T
        }
    }
}
