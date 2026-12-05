package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.model.PracticeSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PracticeHistoryUiState(
    val isLoading: Boolean = true,
    val inProgressSession: PracticeSession? = null,
    val completedSessions: List<PracticeSession> = emptyList(),
)

class PracticeHistoryViewModel(
    practiceRepository: PracticeRepository,
) : ViewModel() {

    val uiState: StateFlow<PracticeHistoryUiState> = combine(
        practiceRepository.observeInProgressSession(),
        practiceRepository.observeCompletedSessions(),
    ) { active, completed ->
        PracticeHistoryUiState(
            isLoading = false,
            inProgressSession = active,
            completedSessions = completed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PracticeHistoryUiState(isLoading = true),
    )

    companion object {
        fun provideFactory(
            practiceRepository: PracticeRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PracticeHistoryViewModel(practiceRepository) as T
        }
    }
}
