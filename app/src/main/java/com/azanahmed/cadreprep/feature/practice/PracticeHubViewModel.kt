package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.BookmarkRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PracticeHubUiState(
    val isLoading: Boolean = true,
    val subjects: List<Subject> = emptyList(),
    val topicsBySubject: Map<String, List<Topic>> = emptyMap(),
    val inProgressSession: PracticeSession? = null,
    val completedSessionCount: Int = 0,
    val bookmarkCount: Int = 0,
    val availableQuestionCount: Int = 0,
    val isDebugContentAllowed: Boolean = false,
)

class PracticeHubViewModel(
    directoryRepository: DirectoryRepository,
    practiceRepository: PracticeRepository,
    bookmarkRepository: BookmarkRepository,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    val uiState: StateFlow<PracticeHubUiState> = combine(
        directoryRepository.observeSubjects(),
        directoryRepository.observeAllTopics(),
        practiceRepository.observeInProgressSession(),
        practiceRepository.observeCompletedSessions(),
        bookmarkRepository.observeBookmarkCount(),
        practiceRepository.observeAvailableQuestionCount(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val subjects = values[0] as List<Subject>
        @Suppress("UNCHECKED_CAST")
        val topics = values[1] as List<Topic>
        val inProgress = values[2] as PracticeSession?
        @Suppress("UNCHECKED_CAST")
        val completed = values[3] as List<PracticeSession>
        val bookmarkCount = values[4] as Int
        val availableCount = values[5] as Int

        PracticeHubUiState(
            isLoading = false,
            subjects = subjects,
            topicsBySubject = topics.groupBy { it.subjectId },
            inProgressSession = inProgress,
            completedSessionCount = completed.size,
            bookmarkCount = bookmarkCount,
            availableQuestionCount = availableCount,
            isDebugContentAllowed = isDebugContentAllowed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PracticeHubUiState(
            isLoading = true,
            isDebugContentAllowed = isDebugContentAllowed,
        ),
    )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            practiceRepository: PracticeRepository,
            bookmarkRepository: BookmarkRepository,
            isDebugContentAllowed: Boolean,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PracticeHubViewModel(
                    directoryRepository = directoryRepository,
                    practiceRepository = practiceRepository,
                    bookmarkRepository = bookmarkRepository,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}
