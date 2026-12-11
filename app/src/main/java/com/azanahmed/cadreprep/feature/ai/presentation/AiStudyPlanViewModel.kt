package com.azanahmed.cadreprep.feature.ai.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.feature.ai.data.AiRepositoryException
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiFailure
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportInput
import com.azanahmed.cadreprep.feature.ai.domain.GenerateAiStudyPlanUseCase
import com.azanahmed.cadreprep.feature.ai.domain.ManageSavedAiArtifactsUseCase
import com.azanahmed.cadreprep.feature.ai.domain.SavedAiArtifactSummary
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanDraft
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanFocusPreference
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import com.azanahmed.cadreprep.feature.analytics.data.AnalyticsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

data class AiStudyPlanUiState(
    val isLoading: Boolean = true,
    val aiTutorEnabled: Boolean = true,
    val focusPreference: StudyPlanFocusPreference = StudyPlanFocusPreference.BALANCED_SEVEN_DAY,
    val targetDays: Int = 5,
    val dailyMinutesBudget: Int = 45,
    val dailyQuestionTarget: Int = 20,
    val weakTopicsCount: Int = 0,
    val activeMistakesCount: Int = 0,
    val isGenerating: Boolean = false,
    val showConsentDialog: Boolean = false,
    val currentDraft: StudyPlanDraft? = null,
    val savedPlans: List<SavedAiArtifactSummary> = emptyList(),
    val selectedSavedPlanDetail: StudyPlanDraft? = null,
    val selectedSavedArtifactId: String? = null,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val errorFailure: AiFailure? = null,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
)

private data class StudyPlanInputsSnapshot(
    val overview: AnalyticsOverview,
    val subjects: List<Subject>,
    val topics: List<Topic>,
    val authorities: List<ExaminationAuthority>,
    val prefs: UserPreferences,
    val savedPlans: List<SavedAiArtifactSummary>,
)

private data class StudyPlanLocalControls(
    val focusPreference: StudyPlanFocusPreference = StudyPlanFocusPreference.BALANCED_SEVEN_DAY,
    val targetDays: Int = 5,
    val dailyMinutesBudget: Int = 45,
    val isGenerating: Boolean = false,
    val showConsentDialog: Boolean = false,
    val currentDraft: StudyPlanDraft? = null,
    val selectedSavedPlanDetail: StudyPlanDraft? = null,
    val selectedSavedArtifactId: String? = null,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val errorFailure: AiFailure? = null,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
)

class AiStudyPlanViewModel(
    analyticsRepository: AnalyticsRepository,
    directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
    private val aiTutorRepository: AiTutorRepository,
    private val generateAiStudyPlanUseCase: GenerateAiStudyPlanUseCase,
    private val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
    initialFocusSubjectId: String? = null,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val controls = MutableStateFlow(
        StudyPlanLocalControls(
            focusPreference = if (initialFocusSubjectId != null) {
                StudyPlanFocusPreference.WEAK_TOPICS_FIRST
            } else {
                StudyPlanFocusPreference.BALANCED_SEVEN_DAY
            },
        ),
    )

    private var latestSnapshot: StudyPlanInputsSnapshot? = null
    private var generationJob: Job? = null

    private val repoFlow = combine(
        analyticsRepository.observeAnalyticsOverview(AnalyticsTimeRange.THIRTY_DAYS),
        directoryRepository.observeSubjects(),
        directoryRepository.observeAllTopics(),
        directoryRepository.observeAllAuthorities(),
        preferencesRepository.userPreferences,
        manageSavedAiArtifactsUseCase.observeStudyPlans(),
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        StudyPlanInputsSnapshot(
            overview = values[0] as AnalyticsOverview,
            subjects = values[1] as List<Subject>,
            topics = values[2] as List<Topic>,
            authorities = values[3] as List<ExaminationAuthority>,
            prefs = values[4] as UserPreferences,
            savedPlans = values[5] as List<SavedAiArtifactSummary>,
        )
    }

    val uiState: StateFlow<AiStudyPlanUiState> = combine(repoFlow, controls) { snapshot, local ->
        latestSnapshot = snapshot
        AiStudyPlanUiState(
            isLoading = false,
            aiTutorEnabled = snapshot.prefs.aiTutorEnabled,
            focusPreference = local.focusPreference,
            targetDays = local.targetDays,
            dailyMinutesBudget = local.dailyMinutesBudget,
            dailyQuestionTarget = snapshot.prefs.dailyQuestionTarget,
            weakTopicsCount = snapshot.overview.weakTopics.size,
            activeMistakesCount = snapshot.overview.activeMistakesCount,
            isGenerating = local.isGenerating,
            showConsentDialog = local.showConsentDialog,
            currentDraft = local.currentDraft,
            savedPlans = snapshot.savedPlans,
            selectedSavedPlanDetail = local.selectedSavedPlanDetail,
            selectedSavedArtifactId = local.selectedSavedArtifactId,
            isSaving = local.isSaving,
            statusMessage = local.statusMessage,
            errorFailure = local.errorFailure,
            showReportDialog = local.showReportDialog,
            isSubmittingReport = local.isSubmittingReport,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiStudyPlanUiState(),
    )

    fun selectFocusPreference(preference: StudyPlanFocusPreference) {
        controls.update { it.copy(focusPreference = preference, statusMessage = null) }
    }

    fun selectTargetDays(days: Int) {
        controls.update { it.copy(targetDays = days.coerceIn(3, 7), statusMessage = null) }
    }

    fun selectDailyMinutesBudget(minutes: Int) {
        controls.update { it.copy(dailyMinutesBudget = minutes.coerceIn(15, 180), statusMessage = null) }
    }

    fun generatePlan() {
        if (controls.value.isGenerating) return
        viewModelScope.launch {
            if (!aiTutorRepository.isAiEnabled()) {
                controls.update {
                    it.copy(
                        errorFailure = AiFailure(
                            AiErrorKind.AI_DISABLED,
                            "AI Study Assistant is turned off in Settings.",
                        ),
                    )
                }
                return@launch
            }
            if (aiTutorRepository.isConsentRequired()) {
                controls.update { it.copy(showConsentDialog = true, errorFailure = null) }
                return@launch
            }
            launchPlanGeneration()
        }
    }

    fun acceptConsentAndGenerate() {
        viewModelScope.launch {
            aiTutorRepository.acceptConsent()
            controls.update { it.copy(showConsentDialog = false) }
            launchPlanGeneration()
        }
    }

    fun dismissConsent() {
        controls.update { it.copy(showConsentDialog = false) }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        controls.update {
            it.copy(
                isGenerating = false,
                statusMessage = "Study plan generation cancelled.",
            )
        }
    }

    private fun launchPlanGeneration() {
        val snapshot = latestSnapshot ?: return
        val local = controls.value
        generationJob?.cancel()
        controls.update {
            it.copy(
                isGenerating = true,
                errorFailure = null,
                statusMessage = null,
            )
        }
        generationJob = viewModelScope.launch {
            try {
                val authorityNames = snapshot.authorities
                    .filter { it.id in snapshot.prefs.selectedExamIds }
                    .map { it.shortName }
                val result = generateAiStudyPlanUseCase(
                    overview = snapshot.overview,
                    subjects = snapshot.subjects,
                    topics = snapshot.topics,
                    selectedAuthorityShortNames = authorityNames,
                    dailyQuestionTarget = snapshot.prefs.dailyQuestionTarget,
                    dailyMinutesBudget = local.dailyMinutesBudget,
                    targetDays = local.targetDays,
                    focusPreference = local.focusPreference,
                )
                result.onSuccess { draft ->
                    controls.update {
                        it.copy(
                            isGenerating = false,
                            currentDraft = draft,
                            selectedSavedPlanDetail = null,
                            selectedSavedArtifactId = null,
                            errorFailure = null,
                        )
                    }
                }.onFailure { throwable ->
                    val failure = (throwable as? AiRepositoryException)?.failure
                        ?: AiFailure(
                            AiErrorKind.UNKNOWN,
                            throwable.message ?: "Unable to generate AI study plan.",
                        )
                    controls.update {
                        it.copy(
                            isGenerating = false,
                            errorFailure = failure,
                        )
                    }
                }
            } catch (_: CancellationException) {
                controls.update { it.copy(isGenerating = false) }
            }
        }
    }

    fun adjustDayMinutes(dayNumber: Int, deltaMinutes: Int) {
        controls.update { state ->
            val draft = state.currentDraft ?: return@update state
            val updatedDays = draft.days.map { item ->
                if (item.dayNumber == dayNumber) {
                    item.copy(estimatedMinutes = (item.estimatedMinutes + deltaMinutes).coerceIn(10, 180))
                } else {
                    item
                }
            }
            state.copy(
                currentDraft = draft.copy(days = updatedDays),
                statusMessage = null,
            )
        }
    }

    fun removeDayItem(dayNumber: Int) {
        controls.update { state ->
            val draft = state.currentDraft ?: return@update state
            if (draft.days.size <= 1) return@update state
            val remaining = draft.days
                .filterNot { it.dayNumber == dayNumber }
                .mapIndexed { idx, day ->
                    day.copy(dayNumber = idx + 1, dayLabel = "Day ${idx + 1}")
                }
            state.copy(
                currentDraft = draft.copy(days = remaining),
                statusMessage = null,
            )
        }
    }

    fun saveDraftLocally() {
        val draft = controls.value.currentDraft ?: return
        if (controls.value.isSaving) return
        viewModelScope.launch {
            controls.update { it.copy(isSaving = true) }
            manageSavedAiArtifactsUseCase.saveStudyPlan(draft)
            controls.update {
                it.copy(
                    isSaving = false,
                    statusMessage = "Study plan saved offline on this device.",
                )
            }
        }
    }

    fun openSavedPlan(summary: SavedAiArtifactSummary) {
        val parsed = runCatching {
            json.decodeFromString<StudyPlanDraft>(summary.contentJson)
        }.getOrNull()
        controls.update {
            it.copy(
                selectedSavedPlanDetail = parsed,
                selectedSavedArtifactId = summary.artifactId,
                statusMessage = if (parsed == null) "Could not read saved study plan." else null,
            )
        }
    }

    fun closeSavedPlanDetail() {
        controls.update {
            it.copy(
                selectedSavedPlanDetail = null,
                selectedSavedArtifactId = null,
            )
        }
    }

    fun deleteSavedPlan(artifactId: String) {
        viewModelScope.launch {
            manageSavedAiArtifactsUseCase.deleteArtifact(artifactId)
            controls.update { state ->
                val clearedDetail = if (state.selectedSavedArtifactId == artifactId) null else state.selectedSavedPlanDetail
                val clearedId = if (state.selectedSavedArtifactId == artifactId) null else state.selectedSavedArtifactId
                state.copy(
                    selectedSavedPlanDetail = clearedDetail,
                    selectedSavedArtifactId = clearedId,
                    statusMessage = "Saved study plan deleted.",
                )
            }
        }
    }

    fun openReportDialog() {
        controls.update { it.copy(showReportDialog = true, statusMessage = null) }
    }

    fun dismissReportDialog() {
        controls.update { it.copy(showReportDialog = false) }
    }

    fun submitOutputReport(
        reason: AiOutputReportReason,
        note: String,
    ) {
        val local = controls.value
        if (local.isSubmittingReport) return
        val displayedPlan = local.selectedSavedPlanDetail ?: local.currentDraft
        viewModelScope.launch {
            controls.update { it.copy(isSubmittingReport = true) }
            val result = aiTutorRepository.submitAiOutputReport(
                AiOutputReportInput(
                    featureSurface = AiOutputFeatureSurface.STUDY_PLAN,
                    reason = reason,
                    optionalNote = note,
                    subjectId = displayedPlan?.days?.firstOrNull()?.subjectId,
                    topicId = displayedPlan?.days?.firstOrNull()?.topicId,
                    modelId = displayedPlan?.modelId.orEmpty().ifBlank { AiPolicyConstants.PRIMARY_MODEL_ID },
                    promptVersion = displayedPlan?.promptVersion.orEmpty().ifBlank { AiPolicyConstants.PROMPT_VERSION },
                ),
            )
            controls.update {
                it.copy(
                    isSubmittingReport = false,
                    showReportDialog = false,
                    statusMessage = result.message,
                )
            }
        }
    }

    override fun onCleared() {
        generationJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            analyticsRepository: AnalyticsRepository,
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            aiTutorRepository: AiTutorRepository,
            generateAiStudyPlanUseCase: GenerateAiStudyPlanUseCase,
            manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
            initialFocusSubjectId: String? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AiStudyPlanViewModel(
                    analyticsRepository = analyticsRepository,
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    aiTutorRepository = aiTutorRepository,
                    generateAiStudyPlanUseCase = generateAiStudyPlanUseCase,
                    manageSavedAiArtifactsUseCase = manageSavedAiArtifactsUseCase,
                    initialFocusSubjectId = initialFocusSubjectId,
                ) as T
        }
    }
}
