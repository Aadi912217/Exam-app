package com.azanahmed.cadreprep.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.data.DirectoryRepository
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class HomeViewModel(
    directoryRepository: DirectoryRepository,
    preferencesRepository: PreferencesRepository,
) : ViewModel() {

    private val allAuthorities = directoryRepository.getAllAuthorities()
    private val coreSubjects = directoryRepository.getCoreSubjects()

    val uiState: StateFlow<HomeUiState> = preferencesRepository.userPreferences
        .map { prefs ->
            val selected = allAuthorities.filter { it.id in prefs.selectedExamIds }
            HomeUiState(
                isLoading = false,
                selectedAuthorities = selected,
                allAuthorities = allAuthorities,
                coreSubjects = coreSubjects,
                dailyQuestionTarget = prefs.dailyQuestionTarget,
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = HomeUiState(
                isLoading = true,
                allAuthorities = allAuthorities,
                coreSubjects = coreSubjects,
            ),
        )

    companion object {
        fun provideFactory(
            directoryRepository: DirectoryRepository,
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                HomeViewModel(directoryRepository, preferencesRepository) as T
        }
    }
}
