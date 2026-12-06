package com.azanahmed.cadreprep.feature.revision.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.model.MistakeFilterStatus
import com.azanahmed.cadreprep.core.model.MistakeSortOrder
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.feature.revision.domain.MistakeQuestionItem
import com.azanahmed.cadreprep.feature.revision.domain.MistakesFilterState
import com.azanahmed.cadreprep.feature.revision.domain.MistakesSummary
import com.azanahmed.cadreprep.feature.revision.domain.RevisionRepository
import com.azanahmed.cadreprep.feature.revision.domain.StartMistakesRevisionUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MistakesHubUiState(
    val isLoading: Boolean = true,
    val isDebugContentAllowed: Boolean = false,
    val summary: MistakesSummary = MistakesSummary(),
    val filterState: MistakesFilterState = MistakesFilterState(),
    val subjects: List<Subject> = emptyList(),
    val availableTopics: List<Topic> = emptyList(),
    val filteredItems: List<MistakeQuestionItem> = emptyList(),
    val retryCandidateIds: List<String> = emptyList(),
    val isStartingRevision: Boolean = false,
    val errorMessage: String? = null,
) {
    val retryCandidateCount: Int
        get() = retryCandidateIds.size
}

class MistakesHubViewModel(
    directoryRepository: DirectoryRepository,
    revisionRepository: RevisionRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val startMistakesRevisionUseCase: StartMistakesRevisionUseCase,
    isDebugContentAllowed: Boolean,
    initialSubjectId: String? = null,
    initialTopicId: String? = null,
) : ViewModel() {

    private val filterState = MutableStateFlow(
        MistakesFilterState(
            subjectId = initialSubjectId,
            topicId = initialTopicId,
        ),
    )
    private val isStartingFlow = MutableStateFlow(false)
    private val errorMessageFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<MistakesHubUiState> = combine(
        directoryRepository.observeSubjects(),
        directoryRepository.observeAllTopics(),
        revisionRepository.observeMistakesSummary(),
        revisionRepository.observeMissedQuestions(),
        filterState,
        isStartingFlow,
        errorMessageFlow,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subjects = values[0] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val allTopics = values[1] as List<Topic>
        val summary = values[2] as MistakesSummary
        @Suppress("UNCHECKED_CAST")
        val allMissed = values[3] as List<MistakeQuestionItem>
        val filters = values[4] as MistakesFilterState
        val isStarting = values[5] as Boolean
        val error = values[6] as String?

        val topicsForSubject = if (filters.subjectId != null) {
            allTopics.filter { it.subjectId == filters.subjectId }
        } else {
            emptyList()
        }

        val matchingSubjectAndTopic = allMissed.filter { item ->
            val matchesSubject = filters.subjectId == null || item.subjectId == filters.subjectId
            val matchesTopic = filters.topicId == null || item.topicId == filters.topicId
            matchesSubject && matchesTopic
        }

        val statusFiltered = matchingSubjectAndTopic.filter { item ->
            when (filters.status) {
                MistakeFilterStatus.NEEDS_REVISION -> item.needsRevision
                MistakeFilterStatus.MASTERED -> !item.needsRevision && item.masteredAtEpochMs != null
                MistakeFilterStatus.ALL -> true
            }
        }

        val sorted = when (filters.sortOrder) {
            MistakeSortOrder.MOST_RECENT -> statusFiltered.sortedWith(
                compareByDescending<MistakeQuestionItem> {
                    it.lastIncorrectAtEpochMs ?: it.lastAttemptedAtEpochMs
                }.thenByDescending { it.incorrectCount },
            )
            MistakeSortOrder.FREQUENTLY_MISSED -> statusFiltered.sortedWith(
                compareByDescending<MistakeQuestionItem> { it.incorrectCount }
                    .thenByDescending { it.lastIncorrectAtEpochMs ?: it.lastAttemptedAtEpochMs },
            )
        }

        val retryIds = if (filters.status == MistakeFilterStatus.NEEDS_REVISION) {
            sorted.map { it.questionId }
        } else {
            matchingSubjectAndTopic.filter { it.needsRevision }.map { it.questionId }
        }

        MistakesHubUiState(
            isLoading = false,
            isDebugContentAllowed = isDebugContentAllowed,
            summary = summary,
            filterState = filters,
            subjects = subjects,
            availableTopics = topicsForSubject,
            filteredItems = sorted,
            retryCandidateIds = retryIds,
            isStartingRevision = isStarting,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MistakesHubUiState(
            isLoading = true,
            isDebugContentAllowed = isDebugContentAllowed,
        ),
    )

    fun selectStatus(status: MistakeFilterStatus) {
        errorMessageFlow.value = null
        filterState.update { it.copy(status = status) }
    }

    fun selectSortOrder(sortOrder: MistakeSortOrder) {
        errorMessageFlow.value = null
        filterState.update { it.copy(sortOrder = sortOrder) }
    }

    fun selectSubject(subjectId: String?) {
        errorMessageFlow.value = null
        filterState.update { it.copy(subjectId = subjectId, topicId = null) }
    }

    fun selectTopic(topicId: String?) {
        errorMessageFlow.value = null
        filterState.update { it.copy(topicId = topicId) }
    }

    fun toggleBookmark(questionId: String) {
        viewModelScope.launch {
            bookmarkRepository.toggleBookmark(questionId)
        }
    }

    fun startRetryMistakes(onSessionStarted: (String) -> Unit) {
        val state = uiState.value
        val candidateIds = state.retryCandidateIds
        if (state.isStartingRevision || candidateIds.isEmpty()) return

        val title = when {
            state.filterState.topicId != null -> {
                val topicName = state.availableTopics
                    .firstOrNull { it.id == state.filterState.topicId }?.name ?: "Topic"
                "Mistakes Revision • $topicName"
            }
            state.filterState.subjectId != null -> {
                val subjectName = state.subjects
                    .firstOrNull { it.id == state.filterState.subjectId }?.name ?: "Subject"
                "Mistakes Revision • $subjectName"
            }
            else -> "Mistakes Revision"
        }

        launchRevision(candidateIds, title, onSessionStarted)
    }

    fun startSingleQuestionRevision(
        item: MistakeQuestionItem,
        onSessionStarted: (String) -> Unit,
    ) {
        if (uiState.value.isStartingRevision) return
        launchRevision(
            questionIds = listOf(item.questionId),
            title = "Revise • ${item.subjectName}",
            onSessionStarted = onSessionStarted,
        )
    }

    private fun launchRevision(
        questionIds: List<String>,
        title: String,
        onSessionStarted: (String) -> Unit,
    ) {
        viewModelScope.launch {
            isStartingFlow.value = true
            errorMessageFlow.value = null
            startMistakesRevisionUseCase(
                explicitQuestionIds = questionIds,
                title = title,
            )
                .onSuccess { session ->
                    isStartingFlow.value = false
                    onSessionStarted(session.sessionId)
                }
                .onFailure { throwable ->
                    isStartingFlow.value = false
                    errorMessageFlow.value = throwable.message ?: "Unable to start mistakes revision."
                }
        }
    }

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            revisionRepository: RevisionRepository,
            bookmarkRepository: BookmarkRepository,
            startMistakesRevisionUseCase: StartMistakesRevisionUseCase,
            isDebugContentAllowed: Boolean,
            initialSubjectId: String? = null,
            initialTopicId: String? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MistakesHubViewModel(
                    directoryRepository = directoryRepository,
                    revisionRepository = revisionRepository,
                    bookmarkRepository = bookmarkRepository,
                    startMistakesRevisionUseCase = startMistakesRevisionUseCase,
                    isDebugContentAllowed = isDebugContentAllowed,
                    initialSubjectId = initialSubjectId,
                    initialTopicId = initialTopicId,
                ) as T
        }
    }
}
