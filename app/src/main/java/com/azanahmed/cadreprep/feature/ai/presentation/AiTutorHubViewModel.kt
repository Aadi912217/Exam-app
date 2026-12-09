package com.azanahmed.cadreprep.feature.ai.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.feature.ai.domain.ManageSavedAiArtifactsUseCase
import com.azanahmed.cadreprep.feature.ai.domain.SavedAiArtifactSummary
import com.azanahmed.cadreprep.feature.analytics.data.AnalyticsRepository
import com.azanahmed.cadreprep.feature.analytics.domain.WeakTopicItem
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AiTutorHubUiState(
    val isLoading: Boolean = true,
    val aiTutorEnabled: Boolean = true,
    val aiDataUseConsentAccepted: Boolean = false,
    val savedPlans: List<SavedAiArtifactSummary> = emptyList(),
    val savedNotes: List<SavedAiArtifactSummary> = emptyList(),
    val weakTopics: List<WeakTopicItem> = emptyList(),
    val activeMistakesCount: Int = 0,
)

class AiTutorHubViewModel(
    preferencesRepository: PreferencesRepository,
    analyticsRepository: AnalyticsRepository,
    private val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
) : ViewModel() {

    val uiState: StateFlow<AiTutorHubUiState> = combine(
        preferencesRepository.userPreferences,
        analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.THIRTY_DAYS),
        manageSavedAiArtifactsUseCase.observeStudyPlans(),
        manageSavedAiArtifactsUseCase.observeStudyMaterials(),
    ) { prefs, overview, plans, notes ->
        AiTutorHubUiState(
            isLoading = false,
            aiTutorEnabled = prefs.aiTutorEnabled,
            aiDataUseConsentAccepted = prefs.aiDataUseConsentAccepted,
            savedPlans = plans,
            savedNotes = notes,
            weakTopics = overview.weakTopics.take(5),
            activeMistakesCount = overview.activeMistakesCount,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiTutorHubUiState(),
    )

    fun deleteArtifact(artifactId: String) {
        viewModelScope.launch {
            manageSavedAiArtifactsUseCase.deleteArtifact(artifactId)
        }
    }

    companion object {
        fun provideFactory(
            preferencesRepository: PreferencesRepository,
            analyticsRepository: AnalyticsRepository,
            manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AiTutorHubViewModel(
                    preferencesRepository = preferencesRepository,
                    analyticsRepository = analyticsRepository,
                    manageSavedAiArtifactsUseCase = manageSavedAiArtifactsUseCase,
                ) as T
        }
    }
}
