package com.azanahmed.cadreprep.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.UserExamPreference
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class OnboardingViewModel(
    directoryRepository: DirectoryRepository,
    private val preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val stepFlow = MutableStateFlow(0)
    private val selectedExamIdsFlow = MutableStateFlow<Set<String>>(emptySet())
    private val dailyTargetFlow = MutableStateFlow(DailyStudyGoal.DEFAULT_TARGET)
    private val submittingFlow = MutableStateFlow(false)

    val uiState: StateFlow<OnboardingUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        stepFlow,
        selectedExamIdsFlow,
        dailyTargetFlow,
        submittingFlow,
    ) { authorities, step, selectedIds, dailyTarget, isSubmitting ->
        OnboardingUiState(
            step = step,
            availableExams = buildExamPreferences(authorities, selectedIds),
            selectedExamIds = selectedIds,
            dailyQuestionTarget = dailyTarget,
            isSubmitting = isSubmitting,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = OnboardingUiState(),
    )

    fun nextStep() {
        stepFlow.update { current ->
            if (current < OnboardingUiState().totalSteps - 1) current + 1 else current
        }
    }

    fun previousStep() {
        stepFlow.update { current ->
            if (current > 0) current - 1 else current
        }
    }

    fun toggleExamSelection(authorityId: String) {
        selectedExamIdsFlow.update { selected ->
            if (authorityId in selected) selected - authorityId else selected + authorityId
        }
    }

    fun selectDailyTarget(target: Int) {
        dailyTargetFlow.value = DailyStudyGoal.sanitize(target)
    }

    fun completeOnboarding(onCompleted: () -> Unit) {
        if (submittingFlow.value) return
        viewModelScope.launch {
            submittingFlow.value = true
            preferencesRepository.completeOnboarding(
                selectedExamIds = selectedExamIdsFlow.value,
                dailyQuestionTarget = dailyTargetFlow.value,
            )
            submittingFlow.value = false
            onCompleted()
        }
    }

    fun skipGoalAndComplete(onCompleted: () -> Unit) {
        if (submittingFlow.value) return
        viewModelScope.launch {
            submittingFlow.value = true
            preferencesRepository.completeOnboarding(
                selectedExamIds = selectedExamIdsFlow.value,
                dailyQuestionTarget = DailyStudyGoal.DEFAULT_TARGET,
            )
            submittingFlow.value = false
            onCompleted()
        }
    }

    private fun buildExamPreferences(
        authorities: List<ExaminationAuthority>,
        selectedIds: Set<String>,
    ): List<UserExamPreference> =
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
