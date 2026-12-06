package com.azanahmed.cadreprep.feature.mockexam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.feature.mockexam.domain.BlueprintValidationResult
import com.azanahmed.cadreprep.feature.mockexam.domain.CustomMockConfig
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintValidator
import java.math.BigDecimal
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CustomMockSetupUiState(
    val isLoading: Boolean = true,
    val title: String = "",
    val selectedAuthorityId: String? = null,
    val selectedExamId: String? = null,
    val durationMinutesInput: String = "30",
    val questionCountInput: String = "20",
    val positiveMarksInput: String = "1.00",
    val negativeMarksInput: String = "0.25",
    val selectedSubjectIds: Set<String> = emptySet(),
    val selectedDifficulty: Difficulty? = null,
    val authorities: List<ExaminationAuthority> = emptyList(),
    val exams: List<ExamProfileSummary> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val availableMatchingCount: Int = 0,
    val validationErrors: List<String> = emptyList(),
    val isSaving: Boolean = false,
    val isDebugContentAllowed: Boolean = false,
) {
    val canCreate: Boolean
        get() = !isSaving && validationErrors.isEmpty() && availableMatchingCount > 0
}

sealed interface CustomMockSetupEvent {
    data class BlueprintCreated(val blueprintId: String) : CustomMockSetupEvent
    data class ErrorMessage(val message: String) : CustomMockSetupEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class CustomMockSetupViewModel(
    directoryRepository: DirectoryRepository,
    private val blueprintRepository: MockBlueprintRepository,
    private val initialAuthorityId: String?,
    private val initialExamId: String?,
    private val validator: MockBlueprintValidator = MockBlueprintValidator(),
) : ViewModel() {

    private data class DraftState(
        val title: String = "",
        val titleManuallyEdited: Boolean = false,
        val authorityId: String? = null,
        val examId: String? = null,
        val durationMinutesInput: String = "30",
        val questionCountInput: String = "20",
        val positiveMarksInput: String = "1.00",
        val negativeMarksInput: String = "0.25",
        val selectedSubjectIds: Set<String> = emptySet(),
        val selectedDifficulty: Difficulty? = null,
        val isSaving: Boolean = false,
    )

    private val draft = MutableStateFlow(
        DraftState(
            authorityId = initialAuthorityId,
            examId = initialExamId,
        ),
    )

    private val _events = MutableSharedFlow<CustomMockSetupEvent>()
    val events: SharedFlow<CustomMockSetupEvent> = _events.asSharedFlow()

    private val matchingCountFlow = draft.flatMapLatest { state ->
        blueprintRepository.observeEligibleQuestionCountForCustom(state.toConfigOrDefault("Custom Mock"))
    }

    val uiState: StateFlow<CustomMockSetupUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        directoryRepository.observeAllExamProfiles(),
        directoryRepository.observeSubjects(),
        matchingCountFlow,
        draft,
    ) { authorities, exams, subjects, matchingCount, state ->
        val selectedAuth = authorities.firstOrNull { it.id == state.authorityId }
        val resolvedTitle = if (state.titleManuallyEdited) {
            state.title
        } else {
            buildDefaultTitle(selectedAuth?.shortName, state.questionCountInput)
        }

        val parsedConfig = state.toConfigOrNull(resolvedTitle)
        val validationErrors = if (parsedConfig == null) {
            state.parseErrors(resolvedTitle)
        } else {
            when (val res = validator.validateCustomConfig(parsedConfig, matchingCount)) {
                BlueprintValidationResult.Valid -> emptyList()
                is BlueprintValidationResult.Invalid -> res.reasons
            }
        }

        CustomMockSetupUiState(
            isLoading = false,
            title = resolvedTitle,
            selectedAuthorityId = state.authorityId,
            selectedExamId = state.examId,
            durationMinutesInput = state.durationMinutesInput,
            questionCountInput = state.questionCountInput,
            positiveMarksInput = state.positiveMarksInput,
            negativeMarksInput = state.negativeMarksInput,
            selectedSubjectIds = state.selectedSubjectIds,
            selectedDifficulty = state.selectedDifficulty,
            authorities = authorities,
            exams = exams,
            subjects = subjects,
            availableMatchingCount = matchingCount,
            validationErrors = validationErrors,
            isSaving = state.isSaving,
            isDebugContentAllowed = blueprintRepository.isDebugContentAllowed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CustomMockSetupUiState(
            isLoading = true,
            selectedAuthorityId = initialAuthorityId,
            selectedExamId = initialExamId,
            isDebugContentAllowed = blueprintRepository.isDebugContentAllowed,
        ),
    )

    fun updateTitle(value: String) {
        draft.value = draft.value.copy(title = value, titleManuallyEdited = true)
    }

    fun selectAuthority(authorityId: String?, defaultExamId: String? = null) {
        draft.value = draft.value.copy(
            authorityId = authorityId,
            examId = defaultExamId,
        )
    }

    fun selectDurationMinutes(minutes: Int) {
        draft.value = draft.value.copy(durationMinutesInput = minutes.toString())
    }

    fun updateDurationInput(raw: String) {
        draft.value = draft.value.copy(durationMinutesInput = raw.filter { it.isDigit() }.take(3))
    }

    fun selectQuestionCount(count: Int) {
        draft.value = draft.value.copy(questionCountInput = count.toString())
    }

    fun updateQuestionCountInput(raw: String) {
        draft.value = draft.value.copy(questionCountInput = raw.filter { it.isDigit() }.take(3))
    }

    fun selectPositiveMarks(value: String) {
        draft.value = draft.value.copy(positiveMarksInput = value)
    }

    fun selectNegativeMarks(value: String) {
        draft.value = draft.value.copy(negativeMarksInput = value)
    }

    fun toggleSubject(subjectId: String) {
        val current = draft.value.selectedSubjectIds
        val updated = if (subjectId in current) current - subjectId else current + subjectId
        draft.value = draft.value.copy(selectedSubjectIds = updated)
    }

    fun clearSubjects() {
        draft.value = draft.value.copy(selectedSubjectIds = emptySet())
    }

    fun selectDifficulty(difficulty: Difficulty?) {
        draft.value = draft.value.copy(selectedDifficulty = difficulty)
    }

    fun createAndContinueToBriefing() {
        val snapshot = uiState.value
        if (!snapshot.canCreate) return
        val config = CustomMockConfig(
            title = snapshot.title.trim(),
            examId = snapshot.selectedExamId,
            authorityId = snapshot.selectedAuthorityId,
            durationMinutes = snapshot.durationMinutesInput.toIntOrNull() ?: return,
            questionCount = snapshot.questionCountInput.toIntOrNull() ?: return,
            positiveMarks = snapshot.positiveMarksInput.toBigDecimalOrNull() ?: return,
            negativeMarks = snapshot.negativeMarksInput.toBigDecimalOrNull() ?: return,
            selectedSubjectIds = snapshot.selectedSubjectIds,
            difficulty = snapshot.selectedDifficulty,
        )

        viewModelScope.launch {
            draft.value = draft.value.copy(isSaving = true)
            blueprintRepository.saveCustomBlueprint(config)
                .onSuccess { blueprint ->
                    draft.value = draft.value.copy(isSaving = false)
                    _events.emit(CustomMockSetupEvent.BlueprintCreated(blueprint.blueprintId))
                }
                .onFailure { error ->
                    draft.value = draft.value.copy(isSaving = false)
                    _events.emit(
                        CustomMockSetupEvent.ErrorMessage(
                            error.message ?: "Unable to create custom simulation.",
                        ),
                    )
                }
        }
    }

    private fun buildDefaultTitle(authorityShortName: String?, countRaw: String): String {
        val prefix = authorityShortName?.let { "$it Custom" } ?: "Custom"
        val count = countRaw.toIntOrNull()?.takeIf { it > 0 }
        return if (count != null) "$prefix Simulation ($count Qs)" else "$prefix Simulation"
    }

    private fun DraftState.toConfigOrDefault(resolvedTitle: String): CustomMockConfig = CustomMockConfig(
        title = resolvedTitle.ifBlank { "Custom Simulation" },
        examId = examId,
        authorityId = authorityId,
        durationMinutes = durationMinutesInput.toIntOrNull()?.coerceAtLeast(1) ?: 30,
        questionCount = questionCountInput.toIntOrNull()?.coerceAtLeast(1) ?: 20,
        positiveMarks = positiveMarksInput.toBigDecimalOrNull() ?: BigDecimal.ONE,
        negativeMarks = negativeMarksInput.toBigDecimalOrNull() ?: BigDecimal.ZERO,
        selectedSubjectIds = selectedSubjectIds,
        difficulty = selectedDifficulty,
    )

    private fun DraftState.toConfigOrNull(resolvedTitle: String): CustomMockConfig? {
        val mins = durationMinutesInput.toIntOrNull() ?: return null
        val count = questionCountInput.toIntOrNull() ?: return null
        val pos = positiveMarksInput.toBigDecimalOrNull() ?: return null
        val neg = negativeMarksInput.toBigDecimalOrNull() ?: return null
        return CustomMockConfig(
            title = resolvedTitle,
            examId = examId,
            authorityId = authorityId,
            durationMinutes = mins,
            questionCount = count,
            positiveMarks = pos,
            negativeMarks = neg,
            selectedSubjectIds = selectedSubjectIds,
            difficulty = selectedDifficulty,
        )
    }

    private fun DraftState.parseErrors(resolvedTitle: String): List<String> {
        val errs = mutableListOf<String>()
        if (resolvedTitle.isBlank()) errs += "Simulation title cannot be blank."
        if (durationMinutesInput.toIntOrNull() == null) errs += "Enter a valid duration in minutes."
        if (questionCountInput.toIntOrNull() == null) errs += "Enter a valid question count."
        if (positiveMarksInput.toBigDecimalOrNull() == null) errs += "Enter valid positive marks."
        if (negativeMarksInput.toBigDecimalOrNull() == null) errs += "Enter valid negative marks deduction."
        return errs
    }

    companion object {
        val DURATION_PRESETS = listOf(15, 30, 60, 90, 120)
        val QUESTION_COUNT_PRESETS = listOf(10, 20, 50, 100, 200)
        val POSITIVE_MARK_PRESETS = listOf("1.00", "1.50", "2.00")
        val NEGATIVE_MARK_PRESETS = listOf("0.00", "0.25", "0.33", "0.50", "1.00")

        fun provideFactory(
            directoryRepository: DirectoryRepository,
            blueprintRepository: MockBlueprintRepository,
            initialAuthorityId: String?,
            initialExamId: String?,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                CustomMockSetupViewModel(
                    directoryRepository = directoryRepository,
                    blueprintRepository = blueprintRepository,
                    initialAuthorityId = initialAuthorityId,
                    initialExamId = initialExamId,
                ) as T
        }
    }
}
