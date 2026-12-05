package com.azanahmed.cadreprep.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.UserExamPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val directoryRepository: DirectoryRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val authorities = directoryRepository.getAllAuthorities()

    private val _uiState = MutableStateFlow(
        OnboardingUiState(
            step = 0,
            availableExams = buildExamPreferences(emptySet()),
            selectedExamIds = emptySet(),
            dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
        ),
    )
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    fun nextStep() {
        _uiState.update { state ->
            if (state.step < state.totalSteps - 1) state.copy(step = state.step + 1) else state
        }
    }

    fun previousStep() {
        _uiState.update { state ->
            if (state.step > 0) state.copy(step = state.step - 1) else state
        }
    }

    fun toggleExamSelection(authorityId: String) {
        _uiState.update { state ->
            val updatedIds = if (authorityId in state.selectedExamIds) {
                state.selectedExamIds - authorityId
            } else {
                state.selectedExamIds + authorityId
            }
            state.copy(
                selectedExamIds = updatedIds,
                availableExams = buildExamPreferences(updatedIds),
            )
        }
    }

    fun selectDailyTarget(target: Int) {
        _uiState.update { state ->
            state.copy(dailyQuestionTarget = DailyStudyGoal.sanitize(target))
        }
    }

    fun completeOnboarding(onCompleted: () -> Unit) {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            preferencesRepository.completeOnboarding(
                selectedExamIds = snapshot.selectedExamIds,
                dailyQuestionTarget = snapshot.dailyQuestionTarget,
            )
            _uiState.update { it.copy(isSubmitting = false) }
            onCompleted()
        }
    }

    fun skipGoalAndComplete(onCompleted: () -> Unit) {
        val snapshot = _uiState.value
        if (snapshot.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true) }
            preferencesRepository.completeOnboarding(
                selectedExamIds = snapshot.selectedExamIds,
                dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
            )
            _uiState.update { it.copy(isSubmitting = false) }
            onCompleted()
        }
    }

    private fun buildExamPreferences(selectedIds: Set<String>): List<UserExamPreference> =
        authorities.map { authority ->
            UserExamPreference(
                authorityId = authority.id,
                displayTitle = authority.shortName,
                subtitle = if (authority.isOfficialCommission) {
                    authority.fullName
                } else {
                    "${authority.fullName} — ${authority.classificationLabel}"
                },
                isSelected = authority.id in selectedIds,
            )
        }

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                OnboardingViewModel(directoryRepository, preferencesRepository) as T
        }
    }
}
