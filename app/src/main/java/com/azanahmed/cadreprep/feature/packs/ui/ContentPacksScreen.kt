package com.azanahmed.cadreprep.feature.packs.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Update
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.ContentPackInstallState
import com.azanahmed.cadreprep.core.model.ContentPackSummary
import com.azanahmed.cadreprep.feature.packs.presentation.ContentPacksViewModel
import java.util.Locale

@Composable
fun ContentPacksScreen(
    viewModel: ContentPacksViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val semantic = CadrePrepThemeTokens.semanticColors

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("packs_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.content_packs_title),
                subtitle = "100% free, verified offline question & mock packs",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = { viewModel.refreshCatalog(silentOnFailure = false) },
                        enabled = !uiState.isRefreshing,
                        modifier = Modifier.testTag("packs_refresh_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh content pack catalog",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            if (uiState.isLoading) {
                LoadingStateView(message = "Loading offline content packs...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("packs_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (uiState.isRefreshing) {
                        item {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }

                    if (uiState.wifiOnlyDownloads && !uiState.isWifiConnected) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("packs_wifi_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = semantic.warningContainer,
                                border = BorderStroke(1.dp, semantic.warning),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.WifiOff,
                                        contentDescription = null,
                                        tint = semantic.warning,
                                    )
                                    Text(
                                        text = if (!uiState.isOnline) {
                                            "Offline — installed packs work normally. Connect to Wi-Fi to refresh or download packs."
                                        } else {
                                            "Wi-Fi Only Downloads is active. Connect to Wi-Fi or turn off Wi-Fi Only in Account & Sync settings."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }

                    uiState.statusMessage?.let { msg ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("packs_status_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = semantic.successContainer,
                                border = BorderStroke(1.dp, semantic.success),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::dismissMessages) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    uiState.errorMessage?.let { err ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("packs_error_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = viewModel::dismissMessages) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.packs.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Public Packs Available Yet",
                                message = stringResource(R.string.content_packs_empty_notice),
                                icon = Icons.Outlined.Inventory2,
                                actionLabel = "Check for Updates",
                                actionTestTag = "packs_empty_state",
                                onActionClick = { viewModel.refreshCatalog(silentOnFailure = false) },
                            )
                        }
                    } else {
                        items(uiState.packs, key = { it.packId }) { pack ->
                            ContentPackCard(
                                pack = pack,
                                onDownloadOrUpdate = { viewModel.downloadOrUpdatePack(pack.packId) },
                                onCancel = { viewModel.cancelDownload(pack.packId) },
                                onRemove = { viewModel.requestRemovePack(pack) },
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.packPendingRemoval?.let { pack ->
        AlertDialog(
            onDismissRequest = viewModel::dismissRemoveDialog,
            modifier = Modifier.testTag("pack_remove_dialog"),
            title = { Text("Remove ${pack.title}?") },
            text = {
                Text(
                    "Removing this offline pack frees device storage. Any past practice attempts, mock scores, or analytics recorded on its questions will remain intact.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmRemovePack,
                    modifier = Modifier.testTag("pack_remove_confirm_button"),
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissRemoveDialog,
                    modifier = Modifier.testTag("pack_remove_cancel_button"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun ContentPackCard(
    pack: ContentPackSummary,
    onDownloadOrUpdate: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit,
) {
    val semantic = CadrePrepThemeTokens.semanticColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("pack_card_${pack.packId}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = semantic.successContainer,
                ) {
                    Text(
                        text = "FREE",
                        style = MaterialTheme.typography.labelSmall,
                        color = semantic.success,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                Text(
                    text = if (pack.installedVersion > 0) {
                        "Installed v${pack.installedVersion} (Latest v${pack.remoteLatestVersion})"
                    } else {
                        "v${pack.remoteLatestVersion}"
                    },
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.secondary,
                )
            }

            Text(
                text = pack.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (pack.description.isNotBlank()) {
                Text(
                    text = pack.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = "${pack.questionCount} MCQ(s) • ${pack.blueprintCount} blueprint(s) • ${formatSizeBytes(pack.sizeBytes)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (pack.installState == ContentPackInstallState.DOWNLOADING ||
                pack.installState == ContentPackInstallState.INSTALLING
            ) {
                LinearProgressIndicator(
                    progress = { (pack.progressPercent.coerceIn(0, 100) / 100f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = if (pack.installState == ContentPackInstallState.INSTALLING) {
                        "Verifying & installing into offline database..."
                    } else {
                        "Downloading (${pack.progressPercent}%)..."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            pack.lastError?.takeIf { it.isNotBlank() }?.let { err ->
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (pack.installState) {
                    ContentPackInstallState.DOWNLOADING,
                    ContentPackInstallState.INSTALLING -> {
                        SecondaryActionButton(
                            text = "Cancel",
                            leadingIcon = Icons.Outlined.Cancel,
                            onClick = onCancel,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pack_cancel_button_${pack.packId}",
                        )
                    }

                    ContentPackInstallState.INSTALLED -> {
                        if (pack.hasUpdateAvailable) {
                            PrimaryActionButton(
                                text = "Update to v${pack.remoteLatestVersion}",
                                leadingIcon = Icons.Outlined.Update,
                                onClick = onDownloadOrUpdate,
                                modifier = Modifier.weight(1f),
                                testTag = "pack_download_button_${pack.packId}",
                            )
                        }
                        SecondaryActionButton(
                            text = "Remove Pack",
                            leadingIcon = Icons.Outlined.DeleteOutline,
                            onClick = onRemove,
                            modifier = Modifier.weight(1f),
                            testTag = "pack_remove_button_${pack.packId}",
                        )
                    }

                    ContentPackInstallState.UPDATE_AVAILABLE -> {
                        PrimaryActionButton(
                            text = "Update to v${pack.remoteLatestVersion}",
                            leadingIcon = Icons.Outlined.Update,
                            onClick = onDownloadOrUpdate,
                            modifier = Modifier.weight(1f),
                            testTag = "pack_download_button_${pack.packId}",
                        )
                        SecondaryActionButton(
                            text = "Remove",
                            leadingIcon = Icons.Outlined.DeleteOutline,
                            onClick = onRemove,
                            modifier = Modifier.weight(1f),
                            testTag = "pack_remove_button_${pack.packId}",
                        )
                    }

                    ContentPackInstallState.AVAILABLE,
                    ContentPackInstallState.FAILED,
                    ContentPackInstallState.REMOVED -> {
                        PrimaryActionButton(
                            text = if (pack.installState == ContentPackInstallState.FAILED) "Retry Download" else "Download Offline",
                            leadingIcon = Icons.Outlined.CloudDownload,
                            onClick = onDownloadOrUpdate,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pack_download_button_${pack.packId}",
                        )
                    }
                }
            }
        }
    }
}

private fun formatSizeBytes(bytes: Long): String = when {
    bytes <= 0L -> "Compact"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}
