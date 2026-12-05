package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionReportRepository
import com.azanahmed.cadreprep.core.model.PracticeReviewFilter
import com.azanahmed.cadreprep.core.model.PracticeReviewItem
import com.azanahmed.cadreprep.core.model.PracticeSessionDetail
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.QuestionReportReason
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PracticeResultUiState(
    val isLoading: Boolean = true,
    val detail: PracticeSessionDetail? = null,
    val selectedFilter: PracticeReviewFilter = PracticeReviewFilter.ALL,
    val filteredItems: List<PracticeReviewItem> = emptyList(),
    val reportTargetQuestion: Question? = null,
    val isSubmittingReport: Boolean = false,
    val reportErrorMessage: String? = null,
)

class PracticeResultViewModel(
    sessionId: String,
    practiceRepository: PracticeRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val questionReportRepository: QuestionReportRepository,
) : ViewModel() {

    private val selectedFilter = MutableStateFlow(PracticeReviewFilter.ALL)
    private val reportTarget = MutableStateFlow<Question?>(null)
    private val isSubmittingReport = MutableStateFlow(false)
    private val reportError = MutableStateFlow<String?>(null)

    private val _snackbarMessages = MutableSharedFlow<String>()
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<PracticeResultUiState> = combine(
        practiceRepository.observeSessionDetail(sessionId),
        selectedFilter,
        reportTarget,
        isSubmittingReport,
        reportError,
    ) { detail, filter, target, submitting, err ->
        val items = detail?.items.orEmpty()
        val filtered = when (filter) {
            PracticeReviewFilter.ALL -> items
            PracticeReviewFilter.CORRECT -> items.filter { it.answer?.isCorrect == true }
            PracticeReviewFilter.INCORRECT -> items.filter { it.answer != null && !it.answer.isCorrect }
            PracticeReviewFilter.UNANSWERED -> items.filter { it.answer == null }
        }
        PracticeResultUiState(
            isLoading = false,
            detail = detail,
            selectedFilter = filter,
            filteredItems = filtered,
            reportTargetQuestion = target,
            isSubmittingReport = submitting,
            reportErrorMessage = err,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PracticeResultUiState(isLoading = true),
    )

    fun selectFilter(filter: PracticeReviewFilter) {
        selectedFilter.value = filter
    }

    fun toggleBookmark(questionId: String) {
        viewModelScope.launch {
            val added = bookmarkRepository.toggleBookmark(questionId)
            _snackbarMessages.emit(if (added) "Question bookmarked" else "Bookmark removed")
        }
    }

    fun openReportDialog(question: Question) {
        reportError.value = null
        reportTarget.value = question
    }

    fun dismissReportDialog() {
        reportTarget.value = null
        reportError.value = null
    }

    fun submitReport(reason: QuestionReportReason, details: String) {
        val question = reportTarget.value ?: return
        viewModelScope.launch {
            isSubmittingReport.value = true
            reportError.value = null
            questionReportRepository.submitReport(
                questionId = question.questionId,
                contentVersion = question.contentVersion,
                reason = reason,
                details = details,
            ).onSuccess {
                isSubmittingReport.value = false
                reportTarget.value = null
                _snackbarMessages.emit("Report saved locally in your review queue.")
            }.onFailure { throwable ->
                isSubmittingReport.value = false
                reportError.value = throwable.message ?: "Failed to save report."
            }
        }
    }

    companion object {
        fun provideFactory(
            sessionId: String,
            practiceRepository: PracticeRepository,
            bookmarkRepository: BookmarkRepository,
            questionReportRepository: QuestionReportRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PracticeResultViewModel(
                    sessionId = sessionId,
                    practiceRepository = practiceRepository,
                    bookmarkRepository = bookmarkRepository,
                    questionReportRepository = questionReportRepository,
                ) as T
        }
    }
}
