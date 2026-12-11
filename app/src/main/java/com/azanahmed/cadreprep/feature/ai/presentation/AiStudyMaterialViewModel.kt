package com.azanahmed.cadreprep.feature.ai.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiFailure
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportInput
import com.azanahmed.cadreprep.feature.ai.domain.AiStreamState
import com.azanahmed.cadreprep.feature.ai.domain.GenerateAiStudyMaterialUseCase
import com.azanahmed.cadreprep.feature.ai.domain.ManageSavedAiArtifactsUseCase
import com.azanahmed.cadreprep.feature.ai.domain.SavedAiArtifactSummary
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialNote
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialStyle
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

data class AiStudyMaterialUiState(
    val isLoading: Boolean = true,
    val aiTutorEnabled: Boolean = true,
    val subjects: List<Subject> = emptyList(),
    val availableTopics: List<Topic> = emptyList(),
    val selectedSubject: Subject? = null,
    val selectedTopic: Topic? = null,
    val selectedStyle: StudyMaterialStyle = StudyMaterialStyle.CONCEPT_NOTES,
    val customFocusInput: String = "",
    val streamState: AiStreamState = AiStreamState.Idle,
    val generatedNote: StudyMaterialNote? = null,
    val showConsentDialog: Boolean = false,
    val savedMaterials: List<SavedAiArtifactSummary> = emptyList(),
    val selectedSavedNoteDetail: StudyMaterialNote? = null,
    val selectedSavedArtifactId: String? = null,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
) {
    val isGenerating: Boolean
        get() = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
}

private data class MaterialLocalState(
    val selectedSubjectId: String? = null,
    val selectedTopicId: String? = null,
    val selectedStyle: StudyMaterialStyle = StudyMaterialStyle.CONCEPT_NOTES,
    val customFocusInput: String = "",
    val streamState: AiStreamState = AiStreamState.Idle,
    val generatedNote: StudyMaterialNote? = null,
    val showConsentDialog: Boolean = false,
    val selectedSavedNoteDetail: StudyMaterialNote? = null,
    val selectedSavedArtifactId: String? = null,
    val isSaving: Boolean = false,
    val statusMessage: String? = null,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
)

class AiStudyMaterialViewModel(
    directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
    private val aiTutorRepository: AiTutorRepository,
    private val generateAiStudyMaterialUseCase: GenerateAiStudyMaterialUseCase,
    private val manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
    initialSubjectId: String? = null,
    initialTopicId: String? = null,
) : ViewModel() {

    private val json = Json { ignoreUnknownKeys = true }
    private val localState = MutableStateFlow(
        MaterialLocalState(
            selectedSubjectId = initialSubjectId,
            selectedTopicId = initialTopicId,
        ),
    )

    private var generationJob: Job? = null
    private var resolvedSubject: Subject? = null
    private var resolvedTopic: Topic? = null

    val uiState: StateFlow<AiStudyMaterialUiState> = combine(
        directoryRepository.observeSubjects(),
        directoryRepository.observeAllTopics(),
        preferencesRepository.userPreferences,
        manageSavedAiArtifactsUseCase.observeStudyMaterials(),
        localState,
    ) { subjects, allTopics, prefs, savedMaterials, local ->
        val subject = subjects.firstOrNull { it.id == local.selectedSubjectId }
            ?: subjects.firstOrNull()
        val topicsForSubject = if (subject != null) {
            allTopics.filter { it.subjectId == subject.id }
        } else {
            emptyList()
        }
        val topic = topicsForSubject.firstOrNull { it.id == local.selectedTopicId }
            ?: topicsForSubject.firstOrNull()

        resolvedSubject = subject
        resolvedTopic = topic

        AiStudyMaterialUiState(
            isLoading = false,
            aiTutorEnabled = prefs.aiTutorEnabled,
            subjects = subjects,
            availableTopics = topicsForSubject,
            selectedSubject = subject,
            selectedTopic = topic,
            selectedStyle = local.selectedStyle,
            customFocusInput = local.customFocusInput,
            streamState = local.streamState,
            generatedNote = local.generatedNote,
            showConsentDialog = local.showConsentDialog,
            savedMaterials = savedMaterials,
            selectedSavedNoteDetail = local.selectedSavedNoteDetail,
            selectedSavedArtifactId = local.selectedSavedArtifactId,
            isSaving = local.isSaving,
            statusMessage = local.statusMessage,
            showReportDialog = local.showReportDialog,
            isSubmittingReport = local.isSubmittingReport,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AiStudyMaterialUiState(),
    )

    fun selectSubject(subjectId: String) {
        localState.update {
            it.copy(
                selectedSubjectId = subjectId,
                selectedTopicId = null,
                statusMessage = null,
            )
        }
    }

    fun selectTopic(topicId: String) {
        localState.update {
            it.copy(
                selectedTopicId = topicId,
                statusMessage = null,
            )
        }
    }

    fun selectStyle(style: StudyMaterialStyle) {
        localState.update {
            it.copy(
                selectedStyle = style,
                statusMessage = null,
            )
        }
    }

    fun updateCustomFocus(input: String) {
        localState.update {
            it.copy(
                customFocusInput = input.take(AiPolicyConstants.MAX_FOLLOW_UP_CHARS),
                statusMessage = null,
            )
        }
    }

    fun generateNotes() {
        if (uiState.value.isGenerating) return
        viewModelScope.launch {
            if (!aiTutorRepository.isAiEnabled()) {
                localState.update {
                    it.copy(
                        streamState = AiStreamState.Error(
                            AiFailure(
                                AiErrorKind.AI_DISABLED,
                                "AI Study Assistant is turned off in Settings.",
                            ),
                        ),
                    )
                }
                return@launch
            }
            if (aiTutorRepository.isConsentRequired()) {
                localState.update { it.copy(showConsentDialog = true) }
                return@launch
            }
            launchGeneration()
        }
    }

    fun acceptConsentAndGenerate() {
        viewModelScope.launch {
            aiTutorRepository.acceptConsent()
            localState.update { it.copy(showConsentDialog = false) }
            launchGeneration()
        }
    }

    fun dismissConsent() {
        localState.update { it.copy(showConsentDialog = false) }
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null
        localState.update {
            it.copy(
                streamState = AiStreamState.Idle,
                statusMessage = "Study material generation cancelled.",
            )
        }
    }

    private fun launchGeneration() {
        val subject = resolvedSubject ?: return
        val topic = resolvedTopic ?: return
        val local = localState.value
        generationJob?.cancel()
        localState.update {
            it.copy(
                streamState = AiStreamState.Loading,
                generatedNote = null,
                selectedSavedNoteDetail = null,
                selectedSavedArtifactId = null,
                statusMessage = null,
            )
        }
        generationJob = viewModelScope.launch {
            try {
                generateAiStudyMaterialUseCase(
                    subject = subject,
                    topic = topic,
                    style = local.selectedStyle,
                    customFocus = local.customFocusInput.trim().takeIf { it.isNotEmpty() },
                ).collect { emitted ->
                    localState.update { current ->
                        val note = if (emitted is AiStreamState.Success) {
                            StudyMaterialNote(
                                title = "${topic.name} — ${local.selectedStyle.label}",
                                subjectId = subject.id,
                                subjectName = subject.name,
                                topicId = topic.id,
                                topicName = topic.name,
                                markdownBody = emitted.fullText,
                                supportsTemporalCaution = subject.supportsTemporalExpiry,
                                modelId = emitted.modelId,
                            )
                        } else {
                            current.generatedNote
                        }
                        current.copy(
                            streamState = emitted,
                            generatedNote = note,
                        )
                    }
                }
            } catch (_: CancellationException) {
                localState.update { it.copy(streamState = AiStreamState.Idle) }
            }
        }
    }

    fun saveCurrentNote() {
        val note = localState.value.generatedNote ?: return
        if (localState.value.isSaving) return
        viewModelScope.launch {
            localState.update { it.copy(isSaving = true) }
            manageSavedAiArtifactsUseCase.saveStudyMaterial(note)
            localState.update {
                it.copy(
                    isSaving = false,
                    statusMessage = "Study notes saved offline on this device.",
                )
            }
        }
    }

    fun openSavedMaterial(summary: SavedAiArtifactSummary) {
        val parsed = runCatching {
            json.decodeFromString<StudyMaterialNote>(summary.contentJson)
        }.getOrNull()
        localState.update {
            it.copy(
                selectedSavedNoteDetail = parsed,
                selectedSavedArtifactId = summary.artifactId,
                statusMessage = if (parsed == null) "Could not read saved notes." else null,
            )
        }
    }

    fun closeSavedMaterialDetail() {
        localState.update {
            it.copy(
                selectedSavedNoteDetail = null,
                selectedSavedArtifactId = null,
            )
        }
    }

    fun deleteSavedMaterial(artifactId: String) {
        viewModelScope.launch {
            manageSavedAiArtifactsUseCase.deleteArtifact(artifactId)
            localState.update { state ->
                val clearedDetail = if (state.selectedSavedArtifactId == artifactId) null else state.selectedSavedNoteDetail
                val clearedId = if (state.selectedSavedArtifactId == artifactId) null else state.selectedSavedArtifactId
                state.copy(
                    selectedSavedNoteDetail = clearedDetail,
                    selectedSavedArtifactId = clearedId,
                    statusMessage = "Saved study notes deleted.",
                )
            }
        }
    }

    fun openReportDialog() {
        localState.update { it.copy(showReportDialog = true, statusMessage = null) }
    }

    fun dismissReportDialog() {
        localState.update { it.copy(showReportDialog = false) }
    }

    fun submitOutputReport(
        reason: AiOutputReportReason,
        note: String,
    ) {
        val local = localState.value
        if (local.isSubmittingReport) return
        val displayedNote = local.selectedSavedNoteDetail ?: local.generatedNote
        viewModelScope.launch {
            localState.update { it.copy(isSubmittingReport = true) }
            val result = aiTutorRepository.submitAiOutputReport(
                AiOutputReportInput(
                    featureSurface = AiOutputFeatureSurface.STUDY_MATERIAL,
                    reason = reason,
                    optionalNote = note,
                    subjectId = displayedNote?.subjectId ?: resolvedSubject?.id,
                    topicId = displayedNote?.topicId ?: resolvedTopic?.id,
                    modelId = displayedNote?.modelId.orEmpty().ifBlank { AiPolicyConstants.PRIMARY_MODEL_ID },
                    promptVersion = displayedNote?.promptVersion.orEmpty().ifBlank { AiPolicyConstants.PROMPT_VERSION },
                ),
            )
            localState.update {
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
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
            aiTutorRepository: AiTutorRepository,
            generateAiStudyMaterialUseCase: GenerateAiStudyMaterialUseCase,
            manageSavedAiArtifactsUseCase: ManageSavedAiArtifactsUseCase,
            initialSubjectId: String? = null,
            initialTopicId: String? = null,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AiStudyMaterialViewModel(
                    directoryRepository = directoryRepository,
                    preferencesRepository = preferencesRepository,
                    aiTutorRepository = aiTutorRepository,
                    generateAiStudyMaterialUseCase = generateAiStudyMaterialUseCase,
                    manageSavedAiArtifactsUseCase = manageSavedAiArtifactsUseCase,
                    initialSubjectId = initialSubjectId,
                    initialTopicId = initialTopicId,
                ) as T
        }
    }
}
