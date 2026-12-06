package com.azanahmed.cadreprep.feature.mockexam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.StartMockAttemptUseCase
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MockBriefingUiState(
    val isLoading: Boolean = true,
    val blueprint: MockExamBlueprint? = null,
    val authority: ExaminationAuthority? = null,
    val rulesConfirmed: Boolean = false,
    val isStarting: Boolean = false,
    val errorMessage: String? = null,
    val isDebugContentAllowed: Boolean = false,
    val canStartByContentPolicy: Boolean = false,
) {
    val canStart: Boolean
        get() = !isLoading &&
            !isStarting &&
            blueprint != null &&
            rulesConfirmed &&
            canStartByContentPolicy
}

sealed interface MockBriefingEvent {
    data class AttemptStarted(val attemptId: String) : MockBriefingEvent
}

class MockBriefingViewModel(
    private val blueprintId: String,
    private val blueprintRepository: MockBlueprintRepository,
    private val directoryRepository: DirectoryRepository,
    private val questionRepository: QuestionRepository,
    private val startMockAttemptUseCase: StartMockAttemptUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        MockBriefingUiState(isDebugContentAllowed = blueprintRepository.isDebugContentAllowed),
    )
    val uiState: StateFlow<MockBriefingUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<MockBriefingEvent>()
    val events: SharedFlow<MockBriefingEvent> = _events.asSharedFlow()

    init {
        loadBriefing()
    }

    private fun loadBriefing() {
        viewModelScope.launch {
            val blueprint = blueprintRepository.getBlueprintById(blueprintId)
            if (blueprint == null) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        blueprint = null,
                        errorMessage = "Mock blueprint could not be found.",
                    )
                }
                return@launch
            }
            val authority = blueprint.authorityId?.let { directoryRepository.getAuthorityById(it) }
            val hasEnoughForAllSections = checkSectionEligibility(blueprint)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    blueprint = blueprint,
                    authority = authority,
                    canStartByContentPolicy = hasEnoughForAllSections,
                    errorMessage = if (hasEnoughForAllSections) {
                        null
                    } else if (blueprintRepository.isDebugContentAllowed) {
                        "Not enough unique questions are currently available in Room to launch this blueprint."
                    } else {
                        "No verified examination questions are published for this blueprint yet."
                    },
                )
            }
        }
    }

    private suspend fun checkSectionEligibility(blueprint: MockExamBlueprint): Boolean {
        if (blueprint.sections.isEmpty()) return false
        val usedIds = HashSet<String>()
        for (section in blueprint.sections.sortedBy { it.orderIndex }) {
            val ids = questionRepository.getMatchingQuestionIds(
                subjectIds = section.constraint.subjectIds,
                topicId = section.constraint.topicId,
                difficulty = section.constraint.difficulty,
                examId = section.constraint.examId,
                attemptFilter = AttemptFilter.ALL,
            ).filter { it !in usedIds }
            if (ids.size < section.questionCount) return false
            usedIds.addAll(ids.take(section.questionCount))
        }
        return true
    }

    fun setRulesConfirmed(confirmed: Boolean) {
        _uiState.update { it.copy(rulesConfirmed = confirmed, errorMessage = null) }
    }

    fun startExamination() {
        val snapshot = _uiState.value
        if (!snapshot.canStart) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStarting = true, errorMessage = null) }
            startMockAttemptUseCase.startBlueprint(blueprintId)
                .onSuccess { attempt ->
                    _uiState.update { it.copy(isStarting = false) }
                    _events.emit(MockBriefingEvent.AttemptStarted(attempt.attemptId))
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isStarting = false,
                            errorMessage = error.message ?: "Unable to start examination.",
                        )
                    }
                }
        }
    }

    companion object {
        fun provideFactory(
            blueprintId: String,
            blueprintRepository: MockBlueprintRepository,
            directoryRepository: DirectoryRepository,
            questionRepository: QuestionRepository,
            startMockAttemptUseCase: StartMockAttemptUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockBriefingViewModel(
                    blueprintId = blueprintId,
                    blueprintRepository = blueprintRepository,
                    directoryRepository = directoryRepository,
                    questionRepository = questionRepository,
                    startMockAttemptUseCase = startMockAttemptUseCase,
                ) as T
        }
    }
}
