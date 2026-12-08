package com.azanahmed.cadreprep.feature.account.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.FirebaseAvailability
import com.azanahmed.cadreprep.core.model.MergeChoice
import com.azanahmed.cadreprep.core.model.OverallSyncStatus
import com.azanahmed.cadreprep.feature.account.presentation.AccountViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AccountScreen(
    viewModel: AccountViewModel,
    onNavigateBack: () -> Unit,
    onOpenContentPacks: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val semantic = CadrePrepThemeTokens.semanticColors

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("account_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.account_settings_title),
                subtitle = if (uiState.profile.isGuest) "Guest Mode (Local-First)" else "Google Cloud Backup",
                onNavigateBack = onNavigateBack,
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
                LoadingStateView(message = "Loading account workspace...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("account_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    uiState.statusBannerMessage?.let { message ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("account_status_banner"),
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
                                        text = message,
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
                                    .testTag("account_error_banner"),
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

                    // Profile & Auth section
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_profile_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (uiState.profile.isGuest) {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.primaryContainer
                                        },
                                    ) {
                                        Icon(
                                            imageVector = if (uiState.profile.isGuest) {
                                                Icons.Outlined.PersonOutline
                                            } else {
                                                Icons.Outlined.VerifiedUser
                                            },
                                            contentDescription = null,
                                            tint = if (uiState.profile.isGuest) {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            } else {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            },
                                            modifier = Modifier
                                                .padding(12.dp)
                                                .size(24.dp),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = if (uiState.profile.isGuest) {
                                                stringResource(R.string.sync_guest_mode_title)
                                            } else {
                                                uiState.profile.displayLabel
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = if (uiState.profile.isGuest) {
                                                stringResource(R.string.sync_guest_mode_summary)
                                            } else {
                                                uiState.profile.email ?: "Signed in with Google"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                if (uiState.profile.isGuest) {
                                    if (!uiState.isGoogleAuthConfigured) {
                                        Text(
                                            text = when (uiState.firebaseAvailability) {
                                                FirebaseAvailability.PLAY_SERVICES_UNAVAILABLE ->
                                                    "Google Play Services is unavailable on this device. Guest offline prep continues normally."
                                                else ->
                                                    "Firebase Google Sign-In is not configured in this build. Local Guest Mode remains active offline."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.warning,
                                        )
                                    }

                                    PrimaryActionButton(
                                        text = if (uiState.isSigningIn) "Signing in with Google..." else "Sign in with Google",
                                        leadingIcon = Icons.AutoMirrored.Outlined.Login,
                                        enabled = !uiState.isSigningIn && uiState.isGoogleAuthConfigured,
                                        onClick = { viewModel.startGoogleSignIn(context) },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "account_google_signin_button",
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        SecondaryActionButton(
                                            text = "Sign Out",
                                            leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                                            enabled = !uiState.isDeletingAccount,
                                            onClick = { viewModel.signOut(context) },
                                            modifier = Modifier.weight(1f),
                                            testTag = "account_signout_button",
                                        )
                                        OutlinedButton(
                                            onClick = viewModel::requestDeleteStep1,
                                            enabled = !uiState.isDeletingAccount,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("account_delete_button"),
                                            colors = ButtonDefaults.outlinedButtonColors(
                                                contentColor = MaterialTheme.colorScheme.error,
                                            ),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteForever,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .padding(end = 6.dp)
                                                    .size(18.dp),
                                            )
                                            Text(if (uiState.isDeletingAccount) "Deleting..." else "Delete Account")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Cloud Sync status card
                    item {
                        SectionHeader(
                            title = "Cloud Synchronisation",
                            subtitle = "Offline-first outbox syncs verified practice, mocks, bookmarks & preferences",
                        )
                    }
                    item {
                        val sync = uiState.syncStatus
                        val badgeLabel = when (sync.overallStatus) {
                            OverallSyncStatus.LOCAL_ONLY_GUEST -> "Local Only (Guest)"
                            OverallSyncStatus.OFFLINE_PENDING -> if (!sync.isOnline) "Offline • Queued" else "Pending Sync"
                            OverallSyncStatus.SYNCING -> "Syncing..."
                            OverallSyncStatus.UP_TO_DATE -> "Up to Date"
                            OverallSyncStatus.ATTENTION_NEEDED -> "Attention Needed"
                            OverallSyncStatus.UNCONFIGURED -> "Cloud Unconfigured"
                        }
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_sync_status_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        if (uiState.isSyncingManual || sync.isSyncRunning) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(
                                                imageVector = if (sync.isOnline && !sync.isGuest) {
                                                    Icons.Outlined.CloudDone
                                                } else {
                                                    Icons.Outlined.CloudOff
                                                },
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = badgeLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = if (sync.isOnline) {
                                            if (sync.isWifiConnected) "Online (Wi-Fi)" else "Online (Cellular)"
                                        } else {
                                            "Offline"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                if (!sync.isGuest) {
                                    Text(
                                        text = "Last synced: ${formatEpochDateTime(sync.lastSuccessfulSyncEpochMs)} • Pending queue: ${sync.pendingOpsCount} • Failed: ${sync.failedOpsCount}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    sync.lastError?.takeIf { it.isNotBlank() }?.let { syncErr ->
                                        Text(
                                            text = "Last notice: $syncErr",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = semantic.warning,
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Automatic Cloud Sync",
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Queue verified attempts & bookmarks automatically",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Switch(
                                            checked = sync.cloudSyncEnabled,
                                            onCheckedChange = viewModel::setCloudSyncEnabled,
                                            modifier = Modifier.testTag("account_cloud_sync_switch"),
                                        )
                                    }

                                    PrimaryActionButton(
                                        text = if (uiState.isSyncingManual) "Syncing..." else "Sync Now",
                                        leadingIcon = Icons.Outlined.Sync,
                                        enabled = !uiState.isSyncingManual && sync.cloudSyncEnabled && sync.isOnline,
                                        onClick = viewModel::syncNow,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "account_sync_now_button",
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Wi-Fi Only Content Pack Downloads",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "Protect mobile data when downloading verified question packs",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Switch(
                                        checked = sync.wifiOnlyDownloads,
                                        onCheckedChange = viewModel::setWifiOnlyDownloads,
                                        modifier = Modifier.testTag("account_wifi_only_switch"),
                                    )
                                }
                            }
                        }
                    }

                    // Content Packs shortcut
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.content_packs_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Download free verified question banks and mock blueprints for offline study.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SecondaryActionButton(
                                    text = "Manage Offline Content Packs",
                                    leadingIcon = Icons.Outlined.DownloadForOffline,
                                    onClick = onOpenContentPacks,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "account_packs_shortcut_button",
                                )
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            title = "Privacy & Academic Integrity",
                            text = "Development sample MCQs stay strictly on this device and are never uploaded to your Google cloud profile.",
                        )
                    }
                }
            }
        }
    }

    // Guest-to-Google Merge Consent Dialog
    uiState.pendingMergePrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = { viewModel.resolvePendingMerge(MergeChoice.CANCEL, context) },
            modifier = Modifier.testTag("guest_merge_dialog"),
            title = { Text("Keep Your Guest Progress?") },
            text = {
                val g = prompt.guestSummary
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "You signed in as ${prompt.email ?: prompt.displayName ?: "your Google account"}. You also have offline activity on this device:",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = "• ${g.practiceSessionCount} practice session(s)\n" +
                            "• ${g.mockAttemptCount} mock exam attempt(s)\n" +
                            "• ${g.attemptEventCount} verified question answer(s)\n" +
                            "• ${g.bookmarkCount} bookmark(s)\n" +
                            "• ${g.dailyChallengeCount} daily challenge(s)",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (g.devExcludedCount > 0) {
                        Text(
                            text = "Note: ${g.devExcludedCount} development sample attempt(s) will remain local-only and will not sync to cloud.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                PrimaryActionButton(
                    text = "Merge Guest Data",
                    onClick = { viewModel.resolvePendingMerge(MergeChoice.MERGE_GUEST_DATA, context) },
                    testTag = "merge_confirm_button",
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { viewModel.resolvePendingMerge(MergeChoice.CANCEL, context) },
                        modifier = Modifier.testTag("merge_cancel_button"),
                    ) {
                        Text("Cancel")
                    }
                    TextButton(
                        onClick = { viewModel.resolvePendingMerge(MergeChoice.SIGN_IN_FRESH_NO_MERGE, context) },
                        modifier = Modifier.testTag("merge_fresh_button"),
                    ) {
                        Text("Start Fresh")
                    }
                }
            },
        )
    }

    // Account Deletion Multi-Step Confirmation
    if (uiState.showDeleteConfirmStep1) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialogs,
            modifier = Modifier.testTag("delete_account_dialog"),
            icon = { Icon(Icons.Outlined.WarningAmber, contentDescription = null) },
            title = { Text("Delete Cloud Account?") },
            text = {
                Text(
                    "This will permanently delete your CadrePrep cloud sync profile, history, mocks, and bookmarks stored in Firebase for this Google account.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::advanceDeleteStep2,
                    modifier = Modifier.testTag("delete_account_step1_next_button"),
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialogs,
                    modifier = Modifier.testTag("delete_account_cancel_button"),
                ) {
                    Text("Cancel")
                }
            },
        )
    }

    if (uiState.showDeleteConfirmStep2) {
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialogs,
            modifier = Modifier.testTag("delete_account_confirm_dialog"),
            icon = {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("Confirm Permanent Deletion") },
            text = {
                Text(
                    "You will be asked to re-verify your Google account. Once confirmed, all synced cloud records and local account records for ${uiState.profile.email ?: "this account"} will be permanently erased.",
                )
            },
            confirmButton = {
                OutlinedButton(
                    onClick = { viewModel.confirmDeleteAccount(context) },
                    modifier = Modifier.testTag("delete_account_confirm_button"),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Verify & Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialogs,
                    modifier = Modifier.testTag("delete_account_cancel_button"),
                ) {
                    Text("Keep Account")
                }
            },
        )
    }
}

private fun formatEpochDateTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return "Never"
    val sdf = SimpleDateFormat("MMM d, yyyy • hh:mm a", Locale.US)
    return sdf.format(Date(epochMs))
}
