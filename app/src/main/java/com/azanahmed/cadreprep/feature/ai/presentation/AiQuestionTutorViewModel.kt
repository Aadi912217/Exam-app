package com.azanahmed.cadreprep.feature.ai.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.model.AiOutputFeatureSurface
import com.azanahmed.cadreprep.core.model.AiOutputReportReason
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.feature.ai.data.AiTutorRepository
import com.azanahmed.cadreprep.feature.ai.domain.AiConversationTurn
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiFailure
import com.azanahmed.cadreprep.feature.ai.domain.AiOutputReportInput
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.AiQuickPrompt
import com.azanahmed.cadreprep.feature.ai.domain.AiStreamState
import com.azanahmed.cadreprep.feature.ai.domain.AiTurnRole
import com.azanahmed.cadreprep.feature.ai.domain.ExplainQuestionWithAiUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface PendingTutorRequest {
    data class Preset(val preset: AiQuickPrompt) : PendingTutorRequest
    data class FollowUp(val text: String) : PendingTutorRequest
}

data class AiQuestionTutorUiState(
    val isSheetVisible: Boolean = false,
    val questionContext: AiQuestionContext? = null,
    val showConsentDialog: Boolean = false,
    val streamState: AiStreamState = AiStreamState.Idle,
    val conversationTurns: List<AiConversationTurn> = emptyList(),
    val followUpInput: String = "",
    val activePreset: AiQuickPrompt? = null,
    val pendingRequest: PendingTutorRequest? = null,
    val lastExecutedRequest: PendingTutorRequest? = null,
    val showReportDialog: Boolean = false,
    val isSubmittingReport: Boolean = false,
    val reportStatusMessage: String? = null,
) {
    val isBusy: Boolean
        get() = streamState is AiStreamState.Loading || streamState is AiStreamState.Streaming
}

class AiQuestionTutorViewModel(
    private val explainQuestionWithAiUseCase: ExplainQuestionWithAiUseCase,
    private val aiTutorRepository: AiTutorRepository,
    private val questionRepository: QuestionRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiQuestionTutorUiState())
    val uiState: StateFlow<AiQuestionTutorUiState> = _uiState.asStateFlow()

    private var activeStreamJob: Job? = null

    fun openForQuestion(
        context: AiQuestionContext,
        initialPreset: AiQuickPrompt = AiQuickPrompt.WHY_CORRECT,
    ) {
        activeStreamJob?.cancel()
        _uiState.value = AiQuestionTutorUiState(
            isSheetVisible = true,
            questionContext = context,
            activePreset = initialPreset,
        )
        executeWithConsentCheck(PendingTutorRequest.Preset(initialPreset))
    }

    fun openForQuestionId(
        questionId: String,
        selectedOptionId: String? = null,
        initialPreset: AiQuickPrompt = AiQuickPrompt.WHY_CORRECT,
    ) {
        activeStreamJob?.cancel()
        _uiState.value = AiQuestionTutorUiState(
            isSheetVisible = true,
            streamState = AiStreamState.Loading,
            activePreset = initialPreset,
        )
        viewModelScope.launch {
            val question = questionRepository.getQuestionById(questionId)
            if (question == null) {
                _uiState.update {
                    it.copy(
                        streamState = AiStreamState.Error(
                            AiFailure(
                                kind = AiErrorKind.POLICY_BLOCKED,
                                userMessage = "This question is not available for AI tutoring in this build.",
                            ),
                        ),
                    )
                }
            } else {
                openForQuestion(
                    context = AiQuestionContext.fromQuestion(question, selectedOptionId),
                    initialPreset = initialPreset,
                )
            }
        }
    }

    fun selectQuickPrompt(preset: AiQuickPrompt) {
        if (_uiState.value.isBusy) return
        _uiState.update { it.copy(activePreset = preset) }
        executeWithConsentCheck(PendingTutorRequest.Preset(preset))
    }

    fun updateFollowUpInput(input: String) {
        val clamped = input.take(AiPolicyConstants.MAX_FOLLOW_UP_CHARS)
        _uiState.update { it.copy(followUpInput = clamped) }
    }

    fun submitFollowUp() {
        if (_uiState.value.isBusy) return
        val trimmed = _uiState.value.followUpInput.trim()
        if (trimmed.isEmpty()) return
        executeWithConsentCheck(PendingTutorRequest.FollowUp(trimmed))
    }

    fun acceptConsentAndContinue() {
        viewModelScope.launch {
            aiTutorRepository.acceptConsent()
            val pending = _uiState.value.pendingRequest
            _uiState.update {
                it.copy(
                    showConsentDialog = false,
                    pendingRequest = null,
                )
            }
            if (pending != null) {
                startStreamingRequest(pending)
            }
        }
    }

    fun dismissConsent() {
        _uiState.update {
            it.copy(
                showConsentDialog = false,
                pendingRequest = null,
                streamState = if (it.conversationTurns.isEmpty()) {
                    AiStreamState.Error(
                        AiFailure(
                            kind = AiErrorKind.CONSENT_REQUIRED,
                            userMessage = "Review and accept the AI Data Notice before sending a question to Gemini.",
                        ),
                    )
                } else {
                    it.streamState
                },
            )
        }
    }

    fun retryLast() {
        if (_uiState.value.isBusy) return
        val target = _uiState.value.lastExecutedRequest
            ?: _uiState.value.activePreset?.let { PendingTutorRequest.Preset(it) }
            ?: PendingTutorRequest.Preset(AiQuickPrompt.WHY_CORRECT)
        executeWithConsentCheck(target)
    }

    fun cancelGeneration() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        _uiState.update { state ->
            state.copy(
                streamState = AiStreamState.Idle,
            )
        }
    }

    fun openReportDialog() {
        _uiState.update {
            it.copy(
                showReportDialog = true,
                reportStatusMessage = null,
            )
        }
    }

    fun dismissReportDialog() {
        _uiState.update { it.copy(showReportDialog = false) }
    }

    fun submitOutputReport(
        reason: AiOutputReportReason,
        note: String,
    ) {
        val state = _uiState.value
        if (state.isSubmittingReport) return
        val context = state.questionContext
        val modelId = state.conversationTurns
            .lastOrNull { it.role == AiTurnRole.MODEL }
            ?.modelId
            ?.takeIf { it.isNotBlank() }
            ?: AiPolicyConstants.PRIMARY_MODEL_ID

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmittingReport = true) }
            val result = aiTutorRepository.submitAiOutputReport(
                AiOutputReportInput(
                    featureSurface = AiOutputFeatureSurface.QUESTION_TUTOR,
                    reason = reason,
                    optionalNote = note,
                    subjectId = context?.subjectId,
                    topicId = context?.topicId,
                    questionId = context?.questionId,
                    modelId = modelId,
                ),
            )
            _uiState.update {
                it.copy(
                    isSubmittingReport = false,
                    showReportDialog = false,
                    reportStatusMessage = result.message,
                )
            }
        }
    }

    fun closeSheet() {
        activeStreamJob?.cancel()
        activeStreamJob = null
        _uiState.value = AiQuestionTutorUiState()
    }

    private fun executeWithConsentCheck(request: PendingTutorRequest) {
        viewModelScope.launch {
            val enabled = aiTutorRepository.isAiEnabled()
            if (!enabled) {
                _uiState.update {
                    it.copy(
                        streamState = AiStreamState.Error(
                            AiFailure(
                                kind = AiErrorKind.AI_DISABLED,
                                userMessage = "AI Study Assistant is turned off in Settings.",
                            ),
                            priorTurns = it.conversationTurns,
                        ),
                    )
                }
                return@launch
            }
            if (aiTutorRepository.isConsentRequired()) {
                _uiState.update {
                    it.copy(
                        showConsentDialog = true,
                        pendingRequest = request,
                        lastExecutedRequest = request,
                    )
                }
                return@launch
            }
            startStreamingRequest(request)
        }
    }

    private fun startStreamingRequest(request: PendingTutorRequest) {
        val context = _uiState.value.questionContext ?: return
        activeStreamJob?.cancel()
        val priorTurns = _uiState.value.conversationTurns
        val preset = (request as? PendingTutorRequest.Preset)?.preset
        val followUp = (request as? PendingTutorRequest.FollowUp)?.text

        _uiState.update {
            it.copy(
                lastExecutedRequest = request,
                followUpInput = if (followUp != null) "" else it.followUpInput,
                streamState = AiStreamState.Loading,
                reportStatusMessage = null,
            )
        }

        activeStreamJob = viewModelScope.launch {
            try {
                explainQuestionWithAiUseCase(
                    context = context,
                    preset = preset,
                    followUpText = followUp,
                    priorTurns = priorTurns,
                ).collect { emitted ->
                    _uiState.update { current ->
                        when (emitted) {
                            is AiStreamState.Success -> current.copy(
                                streamState = emitted,
                                conversationTurns = emitted.turns,
                            )
                            is AiStreamState.Error -> current.copy(
                                streamState = emitted,
                                conversationTurns = emitted.priorTurns.ifEmpty { current.conversationTurns },
                            )
                            else -> current.copy(streamState = emitted)
                        }
                    }
                }
            } catch (_: CancellationException) {
                _uiState.update { current ->
                    current.copy(streamState = AiStreamState.Idle)
                }
            }
        }
    }

    override fun onCleared() {
        activeStreamJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun provideFactory(
            explainQuestionWithAiUseCase: ExplainQuestionWithAiUseCase,
            aiTutorRepository: AiTutorRepository,
            questionRepository: QuestionRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AiQuestionTutorViewModel(
                    explainQuestionWithAiUseCase = explainQuestionWithAiUseCase,
                    aiTutorRepository = aiTutorRepository,
                    questionRepository = questionRepository,
                ) as T
        }
    }
}
