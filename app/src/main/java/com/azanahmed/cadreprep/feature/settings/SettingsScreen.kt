package com.azanahmed.cadreprep.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.BuildConfig
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.DailyStudyGoal
import com.azanahmed.cadreprep.core.model.EntitlementTier
import com.azanahmed.cadreprep.core.model.ThemeMode
import com.azanahmed.cadreprep.feature.ai.ui.AiConsentModal

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenAccount: () -> Unit = {},
    onOpenContentPacks: () -> Unit = {},
    onOpenMembership: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("settings_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Settings",
                subtitle = "Account, offline packs & preferences",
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .testTag("settings_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                // Theme selector
                item {
                    SectionHeader(
                        title = "Appearance",
                        subtitle = "Choose light, dark, or match your device theme",
                    )
                }
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(vertical = 6.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .selectable(
                                            selected = uiState.themeMode == mode,
                                            onClick = { viewModel.setThemeMode(mode) },
                                            role = Role.RadioButton,
                                        )
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .testTag("theme_option_${mode.name}"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    RadioButton(
                                        selected = uiState.themeMode == mode,
                                        onClick = null,
                                    )
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }

                // Daily goal selector
                item {
                    SectionHeader(
                        title = "Daily Question Goal",
                        subtitle = "Questions targeted per study day",
                    )
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DailyStudyGoal.PRESET_TARGETS.forEach { target ->
                            SelectionChip(
                                label = "$target / day",
                                selected = uiState.dailyQuestionTarget == target,
                                onClick = { viewModel.setDailyQuestionTarget(target) },
                                testTag = "settings_goal_$target",
                            )
                        }
                    }
                }

                // Examination interests
                item {
                    SectionHeader(
                        title = "Examination Interests",
                        subtitle = "Pin authorities or regional recruitment categories to Home",
                    )
                }
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        uiState.examPreferences.forEach { exam ->
                            SelectionChip(
                                label = exam.displayTitle,
                                selected = exam.isSelected,
                                onClick = { viewModel.toggleExamSelection(exam.authorityId) },
                                testTag = "settings_exam_chip_${exam.authorityId}",
                            )
                        }
                    }
                }

                // Account, Cloud Sync & Offline Content Packs
                item {
                    SectionHeader(
                        title = "Account & Offline Content",
                        subtitle = "Optional Google Cloud Backup and downloadable verified packs",
                    )
                }
                item {
                    Card(
                        onClick = onOpenAccount,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_guest_mode_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .testTag("settings_account_row"),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (uiState.accountProfile.isGuest) {
                                    Icons.Outlined.PersonOutline
                                } else {
                                    Icons.Outlined.VerifiedUser
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (uiState.accountProfile.isGuest) {
                                        stringResource(R.string.sync_guest_mode_title)
                                    } else {
                                        uiState.accountProfile.displayLabel
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (uiState.accountProfile.isGuest) {
                                        "Local Guest Mode active • Tap to optionally sign in with Google & enable Cloud Sync."
                                    } else {
                                        "${uiState.accountProfile.email ?: "Google Account"} • Pending queue: ${uiState.syncStatus.pendingOpsCount}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.account_settings_title),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    Card(
                        onClick = onOpenContentPacks,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_packs_row"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DownloadForOffline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.content_packs_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "${uiState.installedPacksCount} verified pack(s) installed • 100% free offline study packs",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.content_packs_title),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                item {
                    Card(
                        onClick = onOpenMembership,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_membership_row"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WorkspacePremium,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.membership_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (uiState.activeEntitlementTier == EntitlementTier.SUPPORTER) {
                                        "Supporter active • Core offline prep permanently free"
                                    } else {
                                        "Free Core active • Preview future supporter & ad policy readiness"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.membership_title),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // AI Study Assistant settings
                item {
                    SectionHeader(
                        title = stringResource(R.string.ai_tutor_title),
                        subtitle = "Optional Gemini-assisted explanations, study plans, and notes",
                    )
                }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_ai_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "Enable AI Tutor & Study Helpers",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "Turn off anytime. Practice, Mock Exams, Mistakes Revision, and Analytics remain 100% available offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(
                                    checked = uiState.aiTutorEnabled,
                                    onCheckedChange = viewModel::setAiTutorEnabled,
                                    modifier = Modifier.testTag("settings_ai_toggle"),
                                )
                            }

                            uiState.aiStatusMessage?.let { msg ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = viewModel::openAiDisclosureDialog,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("settings_ai_disclosure_button"),
                            ) {
                                Text(
                                    if (uiState.aiDataUseConsentAccepted) {
                                        "Review AI Data Disclosure (Accepted)"
                                    } else {
                                        "Review AI Data Disclosure (Pending)"
                                    },
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = viewModel::clearSavedStudyPlans,
                                    enabled = uiState.savedAiPlansCount > 0,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_clear_ai_plans_button"),
                                ) {
                                    Text("Clear AI Plans (${uiState.savedAiPlansCount})")
                                }
                                OutlinedButton(
                                    onClick = viewModel::clearSavedStudyMaterials,
                                    enabled = uiState.savedAiMaterialsCount > 0,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("settings_clear_ai_notes_button"),
                                ) {
                                    Text("Clear AI Notes (${uiState.savedAiMaterialsCount})")
                                }
                            }
                        }
                    }
                }

                // Privacy, Terms & Data Control
                item {
                    SectionHeader(
                        title = stringResource(R.string.settings_legal_section_title),
                        subtitle = stringResource(R.string.settings_legal_section_subtitle),
                    )
                }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_legal_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.openLegalDialog(SettingsLegalDialog.PRIVACY_POLICY) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_privacy_policy_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Policy,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(stringResource(R.string.settings_privacy_policy_label))
                            }
                            OutlinedButton(
                                onClick = { viewModel.openLegalDialog(SettingsLegalDialog.TERMS_OF_SERVICE) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_terms_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(stringResource(R.string.settings_terms_label))
                            }
                            OutlinedButton(
                                onClick = { viewModel.openLegalDialog(SettingsLegalDialog.ACCOUNT_DELETION) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("settings_deletion_help_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = null,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(stringResource(R.string.settings_deletion_guide_label))
                            }
                        }
                    }
                }

                // About CadrePrep & version
                item {
                    SectionHeader(title = "About CadrePrep")
                }
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_about_card"),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "${stringResource(R.string.app_name)} — ${stringResource(R.string.brand_tagline)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = stringResource(R.string.brand_positioning),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }
                    }
                }

                item {
                    DisclaimerBanner(
                        title = "Non-Affiliation Disclaimer",
                        text = stringResource(R.string.disclaimer_non_affiliation_full),
                        testTag = "settings_disclaimer_banner",
                    )
                }
            }
        }
    }

    if (uiState.showAiDisclosureDialog) {
        AiConsentModal(
            onAccept = viewModel::acceptAiConsentFromSettings,
            onDecline = viewModel::dismissAiDisclosureDialog,
        )
    }

    when (uiState.activeLegalDialog) {
        SettingsLegalDialog.PRIVACY_POLICY -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissLegalDialog,
                modifier = Modifier.testTag("settings_privacy_policy_dialog"),
                title = { Text(stringResource(R.string.settings_privacy_policy_label)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CadrePrep works 100% locally in Guest Mode by default. We never collect CNIC numbers, GPS location, contacts, or device photo/media permissions.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "• Optional Google Sign-In syncs only your bookmarks, practice/mock history, daily challenges, preferences, and verified question reports to your private Firebase Firestore scope.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• Optional AI Study Assistant sends only minimized study context and sanitized follow-up prompts (never your email, UID, CNIC, or phone number).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• Closed Beta builds have zero live ads and zero paid purchases active.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = viewModel::dismissLegalDialog,
                        modifier = Modifier.testTag("settings_legal_dialog_close"),
                    ) {
                        Text("Close")
                    }
                },
            )
        }
        SettingsLegalDialog.TERMS_OF_SERVICE -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissLegalDialog,
                modifier = Modifier.testTag("settings_terms_dialog"),
                title = { Text(stringResource(R.string.settings_terms_label)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "CadrePrep is an independent educational self-study companion for Pakistani competitive examinations and is not affiliated with FPSC, PPSC, NTS, ETEA, KPPSC, Gilgit-Baltistan authorities, or any government body.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "• Scores, analytics, and custom simulations are for personal practice only and do not represent official merit rankings.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• AI Tutor explanations and notes are supplementary learning aids; always verify official rules, syllabus updates, and dates on official authority websites.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = viewModel::dismissLegalDialog,
                        modifier = Modifier.testTag("settings_legal_dialog_close"),
                    ) {
                        Text("Close")
                    }
                },
            )
        }
        SettingsLegalDialog.ACCOUNT_DELETION -> {
            AlertDialog(
                onDismissRequest = viewModel::dismissLegalDialog,
                modifier = Modifier.testTag("settings_deletion_help_dialog"),
                title = { Text(stringResource(R.string.settings_deletion_guide_label)) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "You can permanently delete your CadrePrep Google cloud account, private Firestore sync data, Firebase Auth user record, and local signed-in database records directly from Account & Cloud Sync.",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = "• Guest Mode users can also clear local preparation history or uninstall the app, which leaves zero cloud account records behind.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Text(
                            text = "• External Deletion Portal URL and support email will be published alongside Closed Beta / Play Console setup ([OWNER INPUT REQUIRED]).",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            viewModel.dismissLegalDialog()
                            onOpenAccount()
                        },
                        modifier = Modifier.testTag("settings_open_account_from_deletion"),
                    ) {
                        Text("Open Account & Deletion")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = viewModel::dismissLegalDialog,
                        modifier = Modifier.testTag("settings_legal_dialog_close"),
                    ) {
                        Text("Close")
                    }
                },
            )
        }
        null -> Unit
    }
}
