package com.azanahmed.cadreprep.feature.practice

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PracticeSetupUiState(
    val isLoading: Boolean = true,
    val config: PracticeSetupConfig = PracticeSetupConfig(),
    val subjects: List<Subject> = emptyList(),
    val availableTopics: List<Topic> = emptyList(),
    val examProfiles: List<ExamProfileSummary> = emptyList(),
    val matchingQuestionCount: Int = 0,
    val isDebugContentAllowed: Boolean = false,
    val isStarting: Boolean = false,
    val errorMessage: String? = null,
) {
    val effectiveQuestionCount: Int
        get() = minOf(config.targetQuestionCount, matchingQuestionCount)

    val canStart: Boolean
        get() = !isLoading && !isStarting && matchingQuestionCount > 0 && when (config.mode) {
            PracticeMode.SUBJECT -> config.selectedSubjectIds.isNotEmpty()
            PracticeMode.TOPIC -> config.selectedSubjectIds.isNotEmpty() && config.selectedTopicId != null
            PracticeMode.RANDOM -> true
            PracticeMode.DIFFICULTY -> true
            PracticeMode.EXAM -> config.selectedExamProfileId != null
            PracticeMode.MISTAKES_REVISION,
            PracticeMode.BOOKMARK_REVISION,
            PracticeMode.DAILY_CHALLENGE,
            -> false
        }
}

@OptIn(ExperimentalCoroutinesApi::class)
class PracticeSetupViewModel(
    directoryRepository: DirectoryRepository,
    private val practiceRepository: PracticeRepository,
    isDebugContentAllowed: Boolean,
    initialMode: PracticeMode,
    initialSubjectId: String?,
    initialTopicId: String?,
    initialExamProfileId: String?,
) : ViewModel() {

    private val rawConfig = MutableStateFlow(
        PracticeSetupConfig(
            mode = initialMode,
            selectedSubjectIds = if (initialSubjectId != null) setOf(initialSubjectId) else emptySet(),
            selectedTopicId = initialTopicId,
            selectedExamProfileId = initialExamProfileId,
            difficultyFilter = if (initialMode == PracticeMode.DIFFICULTY) {
                DifficultyFilter.MEDIUM
            } else {
                DifficultyFilter.MIXED
            },
        ),
    )

    private val isStartingFlow = MutableStateFlow(false)
    private val errorFlow = MutableStateFlow<String?>(null)

    private val resolvedInputs = combine(
        directoryRepository.observeSubjects(),
        directoryRepository.observeAllTopics(),
        directoryRepository.observeAllExamProfiles(),
        rawConfig,
    ) { subjects, topics, exams, cfg ->
        val normalized = normalizeConfig(cfg, subjects, topics, exams)
        ResolvedSetupData(
            subjects = subjects,
            allTopics = topics,
            exams = exams,
            config = normalized,
        )
    }

    private val matchingCountFlow = resolvedInputs.flatMapLatest { resolved ->
        practiceRepository.observeMatchingQuestionCount(resolved.config)
    }

    val uiState: StateFlow<PracticeSetupUiState> = combine(
        resolvedInputs,
        matchingCountFlow,
        isStartingFlow,
        errorFlow,
    ) { resolved, matchingCount, isStarting, errorMessage ->
        val selectedSubject = resolved.config.selectedSubjectIds.firstOrNull()
        val topicsForSelectedSubject = if (selectedSubject != null) {
            resolved.allTopics.filter { it.subjectId == selectedSubject }
        } else {
            emptyList()
        }

        PracticeSetupUiState(
            isLoading = resolved.subjects.isEmpty() && resolved.exams.isEmpty(),
            config = resolved.config,
            subjects = resolved.subjects,
            availableTopics = topicsForSelectedSubject,
            examProfiles = resolved.exams,
            matchingQuestionCount = matchingCount,
            isDebugContentAllowed = isDebugContentAllowed,
            isStarting = isStarting,
            errorMessage = errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PracticeSetupUiState(
            isLoading = true,
            isDebugContentAllowed = isDebugContentAllowed,
        ),
    )

    fun selectMode(mode: PracticeMode) {
        errorFlow.value = null
        rawConfig.update { current ->
            when (mode) {
                PracticeMode.SUBJECT -> current.copy(
                    mode = mode,
                    selectedSubjectIds = current.selectedSubjectIds.firstOrNull()?.let { setOf(it) } ?: emptySet(),
                    selectedTopicId = null,
                    selectedExamProfileId = null,
                )
                PracticeMode.TOPIC -> current.copy(
                    mode = mode,
                    selectedSubjectIds = current.selectedSubjectIds.firstOrNull()?.let { setOf(it) } ?: emptySet(),
                    selectedExamProfileId = null,
                )
                PracticeMode.RANDOM -> current.copy(
                    mode = mode,
                    selectedTopicId = null,
                )
                PracticeMode.DIFFICULTY -> current.copy(
                    mode = mode,
                    selectedTopicId = null,
                    selectedExamProfileId = null,
                )
                PracticeMode.EXAM -> current.copy(
                    mode = mode,
                    selectedTopicId = null,
                )
                PracticeMode.MISTAKES_REVISION,
                PracticeMode.BOOKMARK_REVISION,
                PracticeMode.DAILY_CHALLENGE,
                -> current
            }
        }
    }

    fun selectSingleSubject(subjectId: String) {
        errorFlow.value = null
        rawConfig.update { current ->
            current.copy(
                selectedSubjectIds = setOf(subjectId),
                selectedTopicId = null,
            )
        }
    }

    fun toggleMultiSubject(subjectId: String) {
        errorFlow.value = null
        rawConfig.update { current ->
            val updated = if (subjectId in current.selectedSubjectIds) {
                current.selectedSubjectIds - subjectId
            } else {
                current.selectedSubjectIds + subjectId
            }
            current.copy(selectedSubjectIds = updated, selectedTopicId = null)
        }
    }

    fun clearSelectedSubjects() {
        errorFlow.value = null
        rawConfig.update { it.copy(selectedSubjectIds = emptySet(), selectedTopicId = null) }
    }

    fun selectTopic(topicId: String?) {
        errorFlow.value = null
        rawConfig.update { it.copy(selectedTopicId = topicId) }
    }

    fun selectExamProfile(examProfileId: String?) {
        errorFlow.value = null
        rawConfig.update { it.copy(selectedExamProfileId = examProfileId) }
    }

    fun selectDifficulty(difficultyFilter: DifficultyFilter) {
        errorFlow.value = null
        rawConfig.update { it.copy(difficultyFilter = difficultyFilter) }
    }

    fun selectAttemptFilter(attemptFilter: AttemptFilter) {
        errorFlow.value = null
        rawConfig.update { it.copy(attemptFilter = attemptFilter) }
    }

    fun selectFeedbackMode(feedbackMode: FeedbackMode) {
        errorFlow.value = null
        rawConfig.update { it.copy(feedbackMode = feedbackMode) }
    }

    fun selectQuestionCount(count: Int) {
        errorFlow.value = null
        rawConfig.update { it.copy(targetQuestionCount = count) }
    }

    fun startPractice(onSessionCreated: (String) -> Unit) {
        val currentState = uiState.value
        if (!currentState.canStart) return
        viewModelScope.launch {
            isStartingFlow.value = true
            errorFlow.value = null
            val result = practiceRepository.createSession(currentState.config)
            isStartingFlow.value = false
            result
                .onSuccess { session -> onSessionCreated(session.sessionId) }
                .onFailure { throwable ->
                    errorFlow.value = throwable.message ?: "Unable to start practice session."
                }
        }
    }

    private fun normalizeConfig(
        cfg: PracticeSetupConfig,
        subjects: List<Subject>,
        topics: List<Topic>,
        exams: List<ExamProfileSummary>,
    ): PracticeSetupConfig {
        val validSubjectIds = subjects.map { it.id }.toSet()
        val cleanedSubjects = cfg.selectedSubjectIds.filter { it in validSubjectIds }.toSet()

        return when (cfg.mode) {
            PracticeMode.SUBJECT -> {
                val chosenSubject = cleanedSubjects.firstOrNull() ?: subjects.firstOrNull()?.id
                val subjectTopics = topics.filter { it.subjectId == chosenSubject }.map { it.id }.toSet()
                val validTopic = cfg.selectedTopicId?.takeIf { it in subjectTopics }
                cfg.copy(
                    selectedSubjectIds = if (chosenSubject != null) setOf(chosenSubject) else emptySet(),
                    selectedTopicId = validTopic,
                    selectedExamProfileId = null,
                )
            }
            PracticeMode.TOPIC -> {
                val chosenSubject = cleanedSubjects.firstOrNull() ?: subjects.firstOrNull()?.id
                val subjectTopics = topics.filter { it.subjectId == chosenSubject }
                val validTopic = cfg.selectedTopicId?.takeIf { id -> subjectTopics.any { it.id == id } }
                    ?: subjectTopics.firstOrNull()?.id
                cfg.copy(
                    selectedSubjectIds = if (chosenSubject != null) setOf(chosenSubject) else emptySet(),
                    selectedTopicId = validTopic,
                    selectedExamProfileId = null,
                )
            }
            PracticeMode.RANDOM -> {
                val validExamIds = exams.map { it.id }.toSet()
                cfg.copy(
                    selectedSubjectIds = cleanedSubjects,
                    selectedTopicId = null,
                    selectedExamProfileId = cfg.selectedExamProfileId?.takeIf { it in validExamIds },
                )
            }
            PracticeMode.DIFFICULTY -> {
                cfg.copy(
                    selectedSubjectIds = cleanedSubjects,
                    selectedTopicId = null,
                    selectedExamProfileId = null,
                )
            }
            PracticeMode.EXAM -> {
                val validExamIds = exams.map { it.id }.toSet()
                val chosenExam = cfg.selectedExamProfileId?.takeIf { it in validExamIds }
                    ?: exams.firstOrNull()?.id
                cfg.copy(
                    selectedSubjectIds = cleanedSubjects,
                    selectedTopicId = null,
                    selectedExamProfileId = chosenExam,
                )
            }
            PracticeMode.MISTAKES_REVISION,
            PracticeMode.BOOKMARK_REVISION,
            PracticeMode.DAILY_CHALLENGE,
            -> cfg.copy(mode = PracticeMode.SUBJECT)
        }
    }

    private data class ResolvedSetupData(
        val subjects: List<Subject>,
        val allTopics: List<Topic>,
        val exams: List<ExamProfileSummary>,
        val config: PracticeSetupConfig,
    )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            practiceRepository: PracticeRepository,
            isDebugContentAllowed: Boolean,
            initialMode: PracticeMode,
            initialSubjectId: String?,
            initialTopicId: String?,
            initialExamProfileId: String?,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                PracticeSetupViewModel(
                    directoryRepository = directoryRepository,
                    practiceRepository = practiceRepository,
                    isDebugContentAllowed = isDebugContentAllowed,
                    initialMode = initialMode,
                    initialSubjectId = initialSubjectId,
                    initialTopicId = initialTopicId,
                    initialExamProfileId = initialExamProfileId,
                ) as T
        }
    }
}
