package com.azanahmed.cadreprep.feature.ai.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanDayItem
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanFocusPreference
import com.azanahmed.cadreprep.feature.ai.presentation.AiStudyPlanViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiStudyPlanScreen(
    viewModel: AiStudyPlanViewModel,
    onNavigateBack: () -> Unit,
    onLaunchAction: (StudyPlanDayItem) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_study_plan_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.ai_study_plan_title),
                subtitle = "Personalized 3–7 day schedule from weak topics & mistakes",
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
                LoadingStateView(message = "Loading analytics summary...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 780.dp)
                        .testTag("ai_study_plan_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!uiState.aiTutorEnabled) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_plan_disabled_card"),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = stringResource(R.string.ai_disabled_message),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    OutlinedButton(onClick = onOpenSettings) {
                                        Text("Open Settings")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            text = "AI Study Plan uses only minimized subject/topic summaries and your goal (${uiState.dailyQuestionTarget} Q/day). Saving a plan does NOT overwrite your daily goal setting.",
                            testTag = "ai_plan_disclaimer_banner",
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Plan Preferences",
                            subtitle = "${uiState.weakTopicsCount} weak topic(s) • ${uiState.activeMistakesCount} active mistake(s)",
                        )
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StudyPlanFocusPreference.entries.forEach { pref ->
                                SelectionChip(
                                    label = pref.label,
                                    selected = uiState.focusPreference == pref,
                                    onClick = { viewModel.selectFocusPreference(pref) },
                                    testTag = "ai_plan_focus_${pref.name}",
                                )
                            }
                        }
                    }

                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(3, 5, 7).forEach { days ->
                                SelectionChip(
                                    label = "$days Days",
                                    selected = uiState.targetDays == days,
                                    onClick = { viewModel.selectTargetDays(days) },
                                    testTag = "ai_plan_days_$days",
                                )
                            }
                            listOf(30, 45, 60, 90).forEach { mins ->
                                SelectionChip(
                                    label = "$mins min/day",
                                    selected = uiState.dailyMinutesBudget == mins,
                                    onClick = { viewModel.selectDailyMinutesBudget(mins) },
                                    testTag = "ai_plan_minutes_$mins",
                                )
                            }
                        }
                    }

                    item {
                        if (uiState.isGenerating) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PrimaryActionButton(
                                    text = "Generating Plan...",
                                    enabled = false,
                                    onClick = {},
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = viewModel::cancelGeneration,
                                    modifier = Modifier.testTag("ai_plan_cancel_button"),
                                ) {
                                    Text("Cancel")
                                }
                            }
                        } else {
                            PrimaryActionButton(
                                text = "Generate AI Study Plan",
                                leadingIcon = Icons.Outlined.AutoAwesome,
                                enabled = uiState.aiTutorEnabled,
                                onClick = viewModel::generatePlan,
                                testTag = "ai_plan_generate_button",
                            )
                        }
                    }

                    uiState.statusMessage?.let { msg ->
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_plan_status_banner"),
                            ) {
                                Text(
                                    text = msg,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }

                    uiState.errorFailure?.let { failure ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_plan_error_card"),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Text(
                                    text = failure.userMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }

                    val displayedPlan = uiState.selectedSavedPlanDetail ?: uiState.currentDraft
                    val isEditableDraft = uiState.selectedSavedPlanDetail == null && uiState.currentDraft != null

                    if (displayedPlan != null) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_plan_draft_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = displayedPlan.planTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!isEditableDraft) {
                                            TextButton(onClick = viewModel::closeSavedPlanDetail) {
                                                Text("Close Saved")
                                            }
                                        }
                                    }
                                    Text(
                                        text = displayedPlan.summary,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = displayedPlan.cautionNote,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    if (isEditableDraft) {
                                        OutlinedButton(
                                            onClick = viewModel::saveDraftLocally,
                                            enabled = !uiState.isSaving,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("ai_plan_save_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.BookmarkAdded,
                                                contentDescription = null,
                                                modifier = Modifier.padding(end = 6.dp),
                                            )
                                            Text("Save Plan Offline")
                                        }
                                    }
                                    TextButton(
                                        onClick = viewModel::openReportDialog,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_plan_report_output_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Flag,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text(text = stringResource(R.string.ai_report_output_action))
                                    }
                                }
                            }
                        }

                        items(displayedPlan.days, key = { it.dayNumber }) { day ->
                            StudyPlanDayCard(
                                day = day,
                                isEditable = isEditableDraft,
                                canRemove = displayedPlan.days.size > 1,
                                onAdjustMinutes = { delta -> viewModel.adjustDayMinutes(day.dayNumber, delta) },
                                onRemoveDay = { viewModel.removeDayItem(day.dayNumber) },
                                onLaunch = { onLaunchAction(day) },
                            )
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Saved Study Plans (${uiState.savedPlans.size})",
                            subtitle = "Stored locally on this device only",
                        )
                    }

                    if (uiState.savedPlans.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Saved Study Plans",
                                message = "Generate a personalized plan above and tap Save Plan Offline to keep it handy.",
                                testTag = "ai_plan_saved_empty_state",
                            )
                        }
                    } else {
                        items(uiState.savedPlans, key = { it.artifactId }) { saved ->
                            Card(
                                onClick = { viewModel.openSavedPlan(saved) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_plan_saved_item_${saved.artifactId}"),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = saved.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = saved.summaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteSavedPlan(saved.artifactId) },
                                        modifier = Modifier.testTag("ai_plan_delete_${saved.artifactId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete saved study plan",
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showConsentDialog) {
        AiConsentModal(
            onAccept = viewModel::acceptConsentAndGenerate,
            onDecline = viewModel::dismissConsent,
        )
    }

    if (uiState.showReportDialog) {
        AiReportOutputDialog(
            isSubmitting = uiState.isSubmittingReport,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = viewModel::submitOutputReport,
        )
    }
}

@Composable
private fun StudyPlanDayCard(
    day: StudyPlanDayItem,
    isEditable: Boolean,
    canRemove: Boolean,
    onAdjustMinutes: (Int) -> Unit,
    onRemoveDay: () -> Unit,
    onLaunch: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_plan_day_${day.dayNumber}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${day.dayLabel} • ${day.focusTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${day.estimatedMinutes}m • ${day.recommendedQuestions} Q",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = day.rationale,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (isEditable) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onAdjustMinutes(-15) },
                        modifier = Modifier.testTag("ai_plan_minus_mins_${day.dayNumber}"),
                    ) {
                        Text("-15m")
                    }
                    OutlinedButton(
                        onClick = { onAdjustMinutes(15) },
                        modifier = Modifier.testTag("ai_plan_plus_mins_${day.dayNumber}"),
                    ) {
                        Text("+15m")
                    }
                    if (canRemove) {
                        TextButton(
                            onClick = onRemoveDay,
                            modifier = Modifier.testTag("ai_plan_remove_day_${day.dayNumber}"),
                        ) {
                            Text("Remove")
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = onLaunch,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_plan_launch_${day.dayNumber}"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 6.dp),
                )
                Text("Start ${day.actionType.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() }}")
            }
        }
    }
}
