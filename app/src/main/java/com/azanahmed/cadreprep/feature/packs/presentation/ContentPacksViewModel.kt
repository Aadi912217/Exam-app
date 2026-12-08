package com.azanahmed.cadreprep.feature.packs.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.model.ContentPackSummary
import com.azanahmed.cadreprep.core.network.ConnectivityMonitor
import com.azanahmed.cadreprep.feature.packs.data.ContentPackRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ContentPacksUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val packs: List<ContentPackSummary> = emptyList(),
    val wifiOnlyDownloads: Boolean = true,
    val isOnline: Boolean = false,
    val isWifiConnected: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val packPendingRemoval: ContentPackSummary? = null,
)

private data class PacksUiOverlay(
    val isRefreshing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val packPendingRemoval: ContentPackSummary? = null,
)

class ContentPacksViewModel(
    private val contentPackRepository: ContentPackRepository,
    preferencesRepository: PreferencesRepository,
    connectivityMonitor: ConnectivityMonitor,
) : ViewModel() {

    private val overlay = MutableStateFlow(PacksUiOverlay())

    val uiState: StateFlow<ContentPacksUiState> = combine(
        contentPackRepository.observePacks(),
        preferencesRepository.userPreferences,
        connectivityMonitor.isOnline,
        connectivityMonitor.isWifiConnected,
        overlay,
    ) { packs, prefs, online, wifi, uiOverlay ->
        ContentPacksUiState(
            isLoading = false,
            isRefreshing = uiOverlay.isRefreshing,
            packs = packs,
            wifiOnlyDownloads = prefs.wifiOnlyDownloads,
            isOnline = online,
            isWifiConnected = wifi,
            statusMessage = uiOverlay.statusMessage,
            errorMessage = uiOverlay.errorMessage,
            packPendingRemoval = uiOverlay.packPendingRemoval,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ContentPacksUiState(isLoading = true),
    )

    init {
        if (connectivityMonitor.isNetworkConnected()) {
            refreshCatalog(silentOnFailure = true)
        }
    }

    fun refreshCatalog(silentOnFailure: Boolean = false) {
        overlay.update { it.copy(isRefreshing = true, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val result = contentPackRepository.refreshCatalog()
            if (result.isSuccess) {
                val count = result.getOrDefault(0)
                val msg = if (!silentOnFailure) {
                    if (count == 0) {
                        "Catalog checked — no public verified packs published yet."
                    } else {
                        "Catalog updated ($count pack(s) listed)."
                    }
                } else {
                    null
                }
                overlay.update { it.copy(isRefreshing = false, statusMessage = msg) }
            } else {
                overlay.update {
                    it.copy(
                        isRefreshing = false,
                        errorMessage = if (silentOnFailure) null else (result.exceptionOrNull()?.message ?: "Could not refresh content catalog."),
                    )
                }
            }
        }
    }

    fun downloadOrUpdatePack(packId: String) {
        overlay.update { it.copy(statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val res = contentPackRepository.downloadAndInstallPack(
                packId = packId,
                enqueueBackgroundOnMetered = true,
            )
            if (res.isSuccess) {
                val installed = res.getOrThrow()
                overlay.update {
                    it.copy(
                        statusMessage = "Installed v${installed.installedVersion} (${installed.importedQuestionCount} MCQ(s), ${installed.importedBlueprintCount} mock blueprint(s)).",
                    )
                }
            } else {
                overlay.update {
                    it.copy(
                        errorMessage = res.exceptionOrNull()?.message ?: "Unable to download content pack.",
                    )
                }
            }
        }
    }

    fun cancelDownload(packId: String) {
        viewModelScope.launch {
            contentPackRepository.cancelDownload(packId)
            overlay.update { it.copy(statusMessage = "Download cancelled.") }
        }
    }

    fun requestRemovePack(pack: ContentPackSummary) {
        overlay.update { it.copy(packPendingRemoval = pack) }
    }

    fun dismissRemoveDialog() {
        overlay.update { it.copy(packPendingRemoval = null) }
    }

    fun confirmRemovePack() {
        val pack = overlay.value.packPendingRemoval ?: return
        overlay.update { it.copy(packPendingRemoval = null, statusMessage = null, errorMessage = null) }
        viewModelScope.launch {
            val res = contentPackRepository.removePack(pack.packId)
            if (res.isSuccess) {
                overlay.update {
                    it.copy(
                        statusMessage = "Removed ${pack.title} from offline storage. Past attempt history remains intact.",
                    )
                }
            } else {
                overlay.update {
                    it.copy(errorMessage = res.exceptionOrNull()?.message ?: "Failed to remove pack.")
                }
            }
        }
    }

    fun dismissMessages() {
        overlay.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    companion object {
        fun provideFactory(
            contentPackRepository: ContentPackRepository,
            preferencesRepository: PreferencesRepository,
            connectivityMonitor: ConnectivityMonitor,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = ContentPacksViewModel(
                contentPackRepository = contentPackRepository,
                preferencesRepository = preferencesRepository,
                connectivityMonitor = connectivityMonitor,
            ) as T
        }
    }
}
