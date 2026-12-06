package com.azanahmed.cadreprep.feature.mockexam.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.database.repository.QuestionRepository
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.feature.mockexam.domain.AutoSubmitExpiredAttemptUseCase
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintRepository
import com.azanahmed.cadreprep.feature.mockexam.domain.MockBlueprintType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.RestoreActiveMockAttemptUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MockHubAvailabilityFilter(val label: String) {
    ALL("All"),
    OFFICIAL_ONLY("Official Patterns"),
    CUSTOM_ONLY("Custom Simulations"),
}

data class MockAuthorityGroupUi(
    val authority: ExaminationAuthority,
    val exams: List<ExamProfileSummary>,
    val officialBlueprints: List<MockExamBlueprint>,
)

data class MockHubUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val selectedAuthorityId: String? = null,
    val availabilityFilter: MockHubAvailabilityFilter = MockHubAvailabilityFilter.ALL,
    val allAuthorities: List<ExaminationAuthority> = emptyList(),
    val authorityGroups: List<MockAuthorityGroupUi> = emptyList(),
    val customBlueprints: List<MockExamBlueprint> = emptyList(),
    val activeAttempt: MockExamAttempt? = null,
    val completedAttemptCount: Int = 0,
    val availableQuestionCount: Int = 0,
    val isDebugContentAllowed: Boolean = false,
)

class MockHubViewModel(
    directoryRepository: DirectoryRepository,
    blueprintRepository: MockBlueprintRepository,
    attemptRepository: MockAttemptRepository,
    questionRepository: QuestionRepository,
    private val autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
    private val restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedAuthorityId = MutableStateFlow<String?>(null)
    private val availabilityFilter = MutableStateFlow(MockHubAvailabilityFilter.ALL)

    init {
        viewModelScope.launch {
            autoSubmitExpiredAttemptUseCase.sweepExpiredAttempts()
        }
    }

    val uiState: StateFlow<MockHubUiState> = combine(
        directoryRepository.observeAllAuthorities(),
        directoryRepository.observeAllExamProfiles(),
        blueprintRepository.observePublishedBlueprints(),
        attemptRepository.observeActiveInProgressAttempt(),
        attemptRepository.observeAllAttempts(),
        questionRepository.observeAvailableQuestionCount(),
        searchQuery,
        selectedAuthorityId,
        availabilityFilter,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val authorities = values[0] as List<ExaminationAuthority>
        @Suppress("UNCHECKED_CAST")
        val examProfiles = values[1] as List<ExamProfileSummary>
        @Suppress("UNCHECKED_CAST")
        val blueprints = values[2] as List<MockExamBlueprint>
        val rawActiveAttempt = values[3] as MockExamAttempt?
        @Suppress("UNCHECKED_CAST")
        val allAttempts = values[4] as List<MockExamAttempt>
        val availableQuestionCount = values[5] as Int
        val query = (values[6] as String).trim()
        val authorityFilter = values[7] as String?
        val modeFilter = values[8] as MockHubAvailabilityFilter

        val validActiveAttempt = restoreActiveMockAttemptUseCase.checkAndSweepIfExpired(rawActiveAttempt)

        val officialBlueprints = blueprints.filter { it.blueprintType == MockBlueprintType.OFFICIAL_VERIFIED }
        val customBlueprints = blueprints
            .filter { it.blueprintType == MockBlueprintType.CUSTOM_SIMULATION }
            .filter { bp ->
                (authorityFilter == null || bp.authorityId == authorityFilter) &&
                    (query.isBlank() || bp.title.contains(query, ignoreCase = true) ||
                        bp.description.contains(query, ignoreCase = true))
            }

        val groups = if (modeFilter == MockHubAvailabilityFilter.CUSTOM_ONLY) {
            emptyList()
        } else {
            authorities
                .filter { authorityFilter == null || it.id == authorityFilter }
                .mapNotNull { authority ->
                    val authExams = examProfiles.filter { it.authorityId == authority.id }
                    val authBlueprints = officialBlueprints.filter { it.authorityId == authority.id }
                    if (modeFilter == MockHubAvailabilityFilter.OFFICIAL_ONLY && authBlueprints.isEmpty()) {
                        return@mapNotNull null
                    }
                    val matchesQuery = query.isBlank() ||
                        authority.shortName.contains(query, ignoreCase = true) ||
                        authority.fullName.contains(query, ignoreCase = true) ||
                        authority.summary.contains(query, ignoreCase = true) ||
                        authExams.any { it.title.contains(query, ignoreCase = true) } ||
                        authBlueprints.any { it.title.contains(query, ignoreCase = true) }

                    if (matchesQuery) {
                        MockAuthorityGroupUi(
                            authority = authority,
                            exams = authExams,
                            officialBlueprints = authBlueprints,
                        )
                    } else {
                        null
                    }
                }
        }

        MockHubUiState(
            isLoading = false,
            searchQuery = query,
            selectedAuthorityId = authorityFilter,
            availabilityFilter = modeFilter,
            allAuthorities = authorities,
            authorityGroups = groups,
            customBlueprints = if (modeFilter == MockHubAvailabilityFilter.OFFICIAL_ONLY) {
                emptyList()
            } else {
                customBlueprints
            },
            activeAttempt = validActiveAttempt,
            completedAttemptCount = allAttempts.count { it.status.isSubmitted },
            availableQuestionCount = availableQuestionCount,
            isDebugContentAllowed = blueprintRepository.isDebugContentAllowed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MockHubUiState(
            isLoading = true,
            isDebugContentAllowed = blueprintRepository.isDebugContentAllowed,
        ),
    )

    fun updateSearchQuery(value: String) {
        searchQuery.value = value
    }

    fun selectAuthorityFilter(authorityId: String?) {
        selectedAuthorityId.value = if (selectedAuthorityId.value == authorityId) null else authorityId
    }

    fun selectAvailabilityFilter(filter: MockHubAvailabilityFilter) {
        availabilityFilter.value = filter
    }

    fun clearFilters() {
        searchQuery.value = ""
        selectedAuthorityId.value = null
        availabilityFilter.value = MockHubAvailabilityFilter.ALL
    }

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            blueprintRepository: MockBlueprintRepository,
            attemptRepository: MockAttemptRepository,
            questionRepository: QuestionRepository,
            autoSubmitExpiredAttemptUseCase: AutoSubmitExpiredAttemptUseCase,
            restoreActiveMockAttemptUseCase: RestoreActiveMockAttemptUseCase,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MockHubViewModel(
                    directoryRepository = directoryRepository,
                    blueprintRepository = blueprintRepository,
                    attemptRepository = attemptRepository,
                    questionRepository = questionRepository,
                    autoSubmitExpiredAttemptUseCase = autoSubmitExpiredAttemptUseCase,
                    restoreActiveMockAttemptUseCase = restoreActiveMockAttemptUseCase,
                ) as T
        }
    }
}
