package com.azanahmed.cadreprep.feature.directory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class DirectoryViewModel(
    private val directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val searchQuery = MutableStateFlow("")
    private val selectedCategory = MutableStateFlow<ExamCategory?>(null)

    val uiState: StateFlow<DirectoryUiState> = combine(
        searchQuery,
        selectedCategory,
        preferencesRepository.userPreferences,
    ) { query, category, prefs ->
        val filteredAuthorities = directoryRepository.searchAuthorities(query, category)
        val filteredAuthorityIds = filteredAuthorities.map { it.id }.toSet()
        val trimmed = query.trim()
        val allProfiles = directoryRepository.getAllExamProfiles()
        val filteredProfiles = allProfiles.filter { profile ->
            val matchesCategory = category == null || profile.authorityId in filteredAuthorityIds
            val matchesQuery = trimmed.isEmpty() ||
                profile.authorityId in filteredAuthorityIds ||
                profile.title.contains(trimmed, ignoreCase = true) ||
                profile.categoryTag.contains(trimmed, ignoreCase = true) ||
                profile.preparationFocusAreas.any { it.contains(trimmed, ignoreCase = true) }
            matchesCategory && matchesQuery
        }

        DirectoryUiState(
            searchQuery = query,
            selectedCategory = category,
            authorities = filteredAuthorities,
            preparationProfiles = filteredProfiles,
            pinnedAuthorityIds = prefs.selectedExamIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DirectoryUiState(
            authorities = directoryRepository.getAllAuthorities(),
            preparationProfiles = directoryRepository.getAllExamProfiles(),
        ),
    )

    fun onSearchQueryChange(query: String) {
        searchQuery.value = query
    }

    fun onCategorySelected(category: ExamCategory?) {
        selectedCategory.value = category
    }

    fun clearFilters() {
        searchQuery.value = ""
        selectedCategory.value = null
    }

    fun getAuthority(authorityId: String): ExaminationAuthority? =
        directoryRepository.getAuthorityById(authorityId)

    fun getProfilesForAuthority(authorityId: String): List<ExamProfileSummary> =
        directoryRepository.getExamProfilesForAuthority(authorityId)

    fun getExamProfile(profileId: String): ExamProfileSummary? =
        directoryRepository.getExamProfileById(profileId)

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                DirectoryViewModel(directoryRepository, preferencesRepository) as T
        }
    }
}
