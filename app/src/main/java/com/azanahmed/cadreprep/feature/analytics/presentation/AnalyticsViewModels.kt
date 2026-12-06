package com.azanahmed.cadreprep.feature.analytics.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.database.repository.PracticeRepository
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig
import com.azanahmed.cadreprep.feature.analytics.data.AnalyticsRepository
import com.azanahmed.cadreprep.feature.analytics.domain.AnalyticsOverview
import com.azanahmed.cadreprep.feature.analytics.domain.SubjectAnalyticsDetail
import com.azanahmed.cadreprep.feature.analytics.domain.WeakTopicItem
import com.azanahmed.cadreprep.feature.revision.domain.StartMistakesRevisionUseCase
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AnalyticsOverviewUiState(
    val isLoading: Boolean = true,
    val isDebugContentAllowed: Boolean = false,
    val timeRange: AnalyticsTimeRange = AnalyticsTimeRange.THIRTY_DAYS,
    val overview: AnalyticsOverview = AnalyticsOverview(),
    val isStartingRevision: Boolean = false,
    val actionError: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class AnalyticsOverviewViewModel(
    private val analyticsRepository: AnalyticsRepository,
    private val practiceRepository: PracticeRepository,
    private val startMistakesRevisionUseCase: StartMistakesRevisionUseCase,
    isDebugContentAllowed: Boolean,
) : ViewModel() {

    private val selectedRange = MutableStateFlow(AnalyticsTimeRange.THIRTY_DAYS)
    private val isStartingFlow = MutableStateFlow(false)
    private val actionErrorFlow = MutableStateFlow<String?>(null)

    private val overviewFlow = selectedRange.flatMapLatest { range ->
        analyticsRepository.observeAnalyticsOverview(range)
    }

    val uiState: StateFlow<AnalyticsOverviewUiState> = combine(
        selectedRange,
        overviewFlow,
        isStartingFlow,
        actionErrorFlow,
    ) { range, overview, isStarting, error ->
        AnalyticsOverviewUiState(
            isLoading = false,
            isDebugContentAllowed = isDebugContentAllowed,
            timeRange = range,
            overview = overview,
            isStartingRevision = isStarting,
            actionError = error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AnalyticsOverviewUiState(
            isLoading = true,
            isDebugContentAllowed = isDebugContentAllowed,
        ),
    )

    fun selectTimeRange(range: AnalyticsTimeRange) {
        actionErrorFlow.value = null
        selectedRange.value = range
    }

    fun startWeakTopicRevision(
        weakTopic: WeakTopicItem,
        onSessionStarted: (String) -> Unit,
    ) {
        if (isStartingFlow.value) return
        viewModelScope.launch {
            isStartingFlow.value = true
            actionErrorFlow.value = null
            val result = if (weakTopic.activeMistakeCount > 0) {
                startMistakesRevisionUseCase(
                    subjectId = weakTopic.subjectId,
                    topicId = weakTopic.topicId,
                    title = "Weak Topic • ${weakTopic.topicName}",
                )
            } else {
                practiceRepository.createSession(
                    PracticeSetupConfig(
                        mode = PracticeMode.TOPIC,
                        selectedSubjectIds = setOf(weakTopic.subjectId),
                        selectedTopicId = weakTopic.topicId,
                        targetQuestionCount = 10,
                    ),
                )
            }
            isStartingFlow.value = false
            result
                .onSuccess { session -> onSessionStarted(session.sessionId) }
                .onFailure { throwable ->
                    actionErrorFlow.value = throwable.message ?: "Unable to start topic revision."
                }
        }
    }

    companion object {
        fun provideFactory(
            analyticsRepository: AnalyticsRepository,
            practiceRepository: PracticeRepository,
            startMistakesRevisionUseCase: StartMistakesRevisionUseCase,
            isDebugContentAllowed: Boolean,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                AnalyticsOverviewViewModel(
                    analyticsRepository = analyticsRepository,
                    practiceRepository = practiceRepository,
                    startMistakesRevisionUseCase = startMistakesRevisionUseCase,
                    isDebugContentAllowed = isDebugContentAllowed,
                ) as T
        }
    }
}

data class SubjectAnalyticsUiState(
    val isLoading: Boolean = true,
    val timeRange: AnalyticsTimeRange = AnalyticsTimeRange.THIRTY_DAYS,
    val detail: SubjectAnalyticsDetail? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class SubjectAnalyticsViewModel(
    private val subjectId: String,
    private val analyticsRepository: AnalyticsRepository,
) : ViewModel() {

    private val selectedRange = MutableStateFlow(AnalyticsTimeRange.THIRTY_DAYS)

    val uiState: StateFlow<SubjectAnalyticsUiState> = selectedRange
        .flatMapLatest { range ->
            analyticsRepository.observeSubjectAnalyticsDetail(subjectId, range)
        }
        .combine(selectedRange) { detail, range ->
            SubjectAnalyticsUiState(
                isLoading = false,
                timeRange = range,
                detail = detail,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = SubjectAnalyticsUiState(isLoading = true),
        )

    fun selectTimeRange(range: AnalyticsTimeRange) {
        selectedRange.value = range
    }

    companion object {
        fun provideFactory(
            subjectId: String,
            analyticsRepository: AnalyticsRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                SubjectAnalyticsViewModel(
                    subjectId = subjectId,
                    analyticsRepository = analyticsRepository,
                ) as T
        }
    }
}
