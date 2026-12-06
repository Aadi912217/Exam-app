package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.model.BookmarkEntry
import com.azanahmed.cadreprep.core.model.Subject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BookmarksUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val selectedSubjectId: String? = null,
    val subjects: List<Subject> = emptyList(),
    val bookmarks: List<BookmarkEntry> = emptyList(),
    val totalBookmarkCount: Int = 0,
    val expandedQuestionIds: Set<String> = emptySet(),
    val isStartingPractice: Boolean = false,
    val errorMessage: String? = null,
)

class BookmarksViewModel(
    directoryRepository: DirectoryRepository,
    private val bookmarkRepository: BookmarkRepository,
    private val practiceRepository: PracticeRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedSubjectId = MutableStateFlow<String?>(null)
    private val expandedIds = MutableStateFlow<Set<String>>(emptySet())
    private val isStartingPractice = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    val uiState: StateFlow<BookmarksUiState> = combine(
        directoryRepository.observeSubjects(),
        bookmarkRepository.observeBookmarks(),
        searchQuery,
        selectedSubjectId,
        expandedIds,
        isStartingPractice,
        errorMessage,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subjects = values[0] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val allBookmarks = values[1] as List<BookmarkEntry>
        val query = values[2] as String
        val subjectFilter = values[3] as String?
        @Suppress("UNCHECKED_CAST")
        val expanded = values[4] as Set<String>
        val starting = values[5] as Boolean
        val error = values[6] as String?

        val trimmed = query.trim()
        val filtered = allBookmarks.filter { entry ->
            val q = entry.question
            val matchesSubject = subjectFilter == null || q.subjectId == subjectFilter
            val matchesQuery = trimmed.isEmpty() ||
                q.statement.contains(trimmed, ignoreCase = true) ||
                q.subjectName.contains(trimmed, ignoreCase = true) ||
                q.topicName.contains(trimmed, ignoreCase = true) ||
                q.explanation.contains(trimmed, ignoreCase = true)
            matchesSubject && matchesQuery
        }

        BookmarksUiState(
            isLoading = false,
            searchQuery = query,
            selectedSubjectId = subjectFilter,
            subjects = subjects,
            bookmarks = filtered,
            totalBookmarkCount = allBookmarks.size,
            expandedQuestionIds = expanded,
            isStartingPractice = starting,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = BookmarksUiState(isLoading = true),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun selectSubjectFilter(subjectId: String?) {
        selectedSubjectId.value = subjectId
    }

    fun toggleExplanation(questionId: String) {
        expandedIds.update { current ->
            if (questionId in current) current - questionId else current + questionId
        }
    }

    fun removeBookmark(questionId: String) {
        viewModelScope.launch {
            bookmarkRepository.removeBookmark(questionId)
        }
    }

    fun startBookmarkedPractice(onSessionCreated: (String) -> Unit) {
        val state = uiState.value
        val subjectFilter = state.selectedSubjectId
        val eligibleCount = if (subjectFilter == null) state.totalBookmarkCount else state.bookmarks.size
        if (isStartingPractice.value || eligibleCount == 0) return
        viewModelScope.launch {
            isStartingPractice.value = true
            errorMessage.value = null
            practiceRepository.createBookmarkedPracticeSession(subjectId = subjectFilter)
                .onSuccess { session ->
                    isStartingPractice.value = false
                    onSessionCreated(session.sessionId)
                }
                .onFailure { throwable ->
                    isStartingPractice.value = false
                    errorMessage.value = throwable.message ?: "Unable to start bookmarked practice."
                }
        }
    }

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            bookmarkRepository: BookmarkRepository,
            practiceRepository: PracticeRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                BookmarksViewModel(
                    directoryRepository = directoryRepository,
                    bookmarkRepository = bookmarkRepository,
                    practiceRepository = practiceRepository,
                ) as T
        }
    }
}
