package com.azanahmed.cadreprep

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepTheme
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.navigation.CadrePrepAppShell
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

sealed interface MainAppUiState {
    data object Loading : MainAppUiState
    data class Ready(val preferences: UserPreferences) : MainAppUiState
}

class MainViewModel(
    preferencesRepository: PreferencesRepository,
) : ViewModel() {

    val uiState: StateFlow<MainAppUiState> = preferencesRepository.userPreferences
        .map<UserPreferences, MainAppUiState> { MainAppUiState.Ready(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = MainAppUiState.Loading,
        )

    companion object {
        fun provideFactory(
            preferencesRepository: PreferencesRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T =
                MainViewModel(preferencesRepository) as T
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = (application as CadrePrepApplication).appContainer
        setContent {
            CadrePrepRoot(appContainer = appContainer)
        }
    }
}

@Composable
fun CadrePrepRoot(
    appContainer: AppContainer,
    modifier: Modifier = Modifier,
) {
    val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.provideFactory(appContainer.preferencesRepository),
    )
    val mainUiState by mainViewModel.uiState.collectAsStateWithLifecycle()

    val themeMode = when (val state = mainUiState) {
        is MainAppUiState.Ready -> state.preferences.themeMode
        MainAppUiState.Loading -> ThemeMode.SYSTEM
    }

    CadrePrepTheme(themeMode = themeMode) {
        Surface(modifier = modifier.fillMaxSize()) {
            when (val state = mainUiState) {
                MainAppUiState.Loading -> {
                    LoadingStateView(message = "Preparing CadrePrep...")
                }
                is MainAppUiState.Ready -> {
                    CadrePrepAppShell(
                        appContainer = appContainer,
                        onboardingCompleted = state.preferences.onboardingCompleted,
                    )
                }
            }
        }
    }
}
