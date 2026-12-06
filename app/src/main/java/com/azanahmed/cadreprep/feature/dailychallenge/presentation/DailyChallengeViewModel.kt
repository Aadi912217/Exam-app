package com.azanahmed.cadreprep.feature.dailychallenge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.feature.dailychallenge.data.DailyChallengeRepository
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeStartOutcome
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSummary
import com.azanahmed.cadreprep.feature.dailychallenge.domain.StreakSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class DailyChallengeUiState(
    val isLoading: Boolean = true,
    val isDebugContentAllowed: Boolean = false,
    val todayChallenge: DailyChallengeSummary? = null,
    val streak: StreakSummary = StreakSummary(),
    val recentHistory: List<DailyChallengeSummary> = emptyList(),
    val isLaunching: Boolean = false,
    val errorMessage: String? = null,
)

class DailyChallengeViewModel(
    private val dailyChallengeRepository: DailyChallengeRepository,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    private val isLaunchingFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)

    val uiState: StateFlow<DailyChallengeUiState> = combine(
        dailyChallengeRepository.observeTodayChallenge(),
        dailyChallengeRepository.observeStreakSummary(),
        dailyChallengeRepository.observeChallengeHistory(),
        isLaunchingFlow,
        errorFlow,
    ) { today, streak, history, isLaunching, error ->
        DailyChallengeUiState(
            isLoading = false,
            isDebugContentAllowed = isDebugContentAllowed,
            todayChallenge = today,
            streak = streak,
            recentHistory = history,
            isLaunching = isLaunching,
            errorMessage = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DailyChallengeUiState(
            isLoading = true,
            isDebugContentAllowed = isDebugContentAllowed,
        ),
    )

    fun startOrResumeChallenge(
        onOpenSession: (String) -> Unit,
        onViewResult: (String) -> Unit,
    ) {
        if (isLaunchingFlow.value) return
        viewModelScope.launch {
            isLaunchingFlow.value = true
            errorFlow.value = null
            dailyChallengeRepository.startOrResumeTodayChallenge()
                .onSuccess { outcome ->
                    isLaunchingFlow.value = false
                    when (outcome) {
                        is DailyChallengeStartOutcome.OpenSession -> onOpenSession(outcome.sessionId)
                        is DailyChallengeStartOutcome.AlreadyCompleted -> {
                            outcome.sessionId?.let(onViewResult)
                        }
                    }
                }
                .onFailure { throwable ->
                    isLaunchingFlow.value = false
                    errorFlow.value = throwable.message ?: "Unable to open today's Daily Challenge."
                }
        }
    }

    companion object {
        fun provideFactory(
            dailyChallengeRepository: DailyChallengeRepository,
            isDebugContentAllowed: Boolean,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DailyChallengeViewModel(
                    dailyChallengeRepository = dailyChallengeRepository,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}
