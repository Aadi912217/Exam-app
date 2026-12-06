package com.azanahmed.cadreprep.feature.mockexam.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockHubAvailabilityFilter
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockHubViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatBigDecimalCompact
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatCountdownMmSs
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatDurationHuman

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MockHubScreen(
    viewModel: MockHubViewModel,
    onCreateCustomMock: (authorityId: String?, examId: String?) -> Unit,
    onOpenBriefing: (String) -> Unit,
    onResumeAttempt: (String) -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Mock Examinations",
                subtitle = "Timed competitive exam simulations",
                actions = {
                    IconButton(
                        onClick = onOpenHistory,
                        modifier = Modifier.testTag("mock_hub_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = "Mock Examination History",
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
                LoadingStateView(message = "Loading mock blueprints and exam pathways...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("mock_hub_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (uiState.isDebugContentAllowed && uiState.availableQuestionCount > 0) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_hub_debug_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = CadrePrepThemeTokens.semanticColors.warningContainer,
                                border = BorderStroke(1.dp, CadrePrepThemeTokens.semanticColors.warning),
                            ) {
                                Text(
                                    text = stringResource(R.string.mock_debug_simulation_notice),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    } else if (!uiState.isDebugContentAllowed && uiState.availableQuestionCount == 0) {
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_hub_release_empty_banner"),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = stringResource(R.string.mock_release_empty_notice),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(14.dp),
                                )
                            }
                        }
                    }

                    uiState.activeAttempt?.let { active ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_hub_resume_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Active Mock In Progress",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = active.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "Question ${active.currentQuestionIndex + 1} of ${active.totalQuestions} • Remaining ~ ${formatCountdownMmSs(active.lastKnownRemainingMs)}",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    PrimaryActionButton(
                                        text = "Resume Mock Examination",
                                        leadingIcon = Icons.Outlined.PlayArrow,
                                        onClick = { onResumeAttempt(active.attemptId) },
                                        testTag = "mock_hub_resume_button",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mock_hub_custom_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Tune,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = "Custom Mock Simulation Builder",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "Configure your own duration, question count (up to available pool), positive/negative marks, subjects, and difficulty.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.mock_custom_simulation_notice),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PrimaryActionButton(
                                        text = "Create Custom Mock",
                                        leadingIcon = Icons.Outlined.AddCircleOutline,
                                        onClick = { onCreateCustomMock(uiState.selectedAuthorityId, null) },
                                        enabled = uiState.availableQuestionCount > 0,
                                        modifier = Modifier.weight(1f),
                                        testTag = "mock_hub_create_custom_button",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = uiState.searchQuery,
                            onValueChange = viewModel::updateSearchQuery,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("mock_hub_search_input"),
                            singleLine = true,
                            label = { Text("Search examinations or authorities") },
                            leadingIcon = {
                                Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                            },
                            trailingIcon = {
                                if (uiState.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                        Icon(
                                            imageVector = Icons.Outlined.Clear,
                                            contentDescription = stringResource(R.string.cd_clear_search),
                                        )
                                    }
                                }
                            },
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    FilterChip(
                                        selected = uiState.selectedAuthorityId == null,
                                        onClick = { viewModel.selectAuthorityFilter(null) },
                                        label = { Text("All Authorities") },
                                        modifier = Modifier.testTag("mock_hub_filter_all"),
                                    )
                                }
                                items(uiState.allAuthorities, key = { it.id }) { auth ->
                                    FilterChip(
                                        selected = uiState.selectedAuthorityId == auth.id,
                                        onClick = { viewModel.selectAuthorityFilter(auth.id) },
                                        label = { Text(auth.shortName) },
                                        modifier = Modifier.testTag("mock_hub_filter_${auth.id}"),
                                    )
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MockHubAvailabilityFilter.entries.forEach { mode ->
                                    FilterChip(
                                        selected = uiState.availabilityFilter == mode,
                                        onClick = { viewModel.selectAvailabilityFilter(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("mock_hub_mode_${mode.name}"),
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.customBlueprints.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Saved Custom Simulations",
                                subtitle = "${uiState.customBlueprints.size} user-configured simulation(s)",
                            )
                        }
                        items(uiState.customBlueprints, key = { it.blueprintId }) { blueprint ->
                            MockBlueprintCard(
                                blueprint = blueprint,
                                isOfficialVerified = false,
                                enabled = uiState.availableQuestionCount > 0,
                                onClick = { onOpenBriefing(blueprint.blueprintId) },
                            )
                        }
                    }

                    if (uiState.authorityGroups.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Examination Authorities & Patterns",
                                subtitle = "Verified official blueprints and authority-linked simulations",
                            )
                        }
                        items(uiState.authorityGroups, key = { it.authority.id }) { group ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_hub_authority_${group.authority.id}"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = group.authority.shortName,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = group.authority.fullName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (group.officialBlueprints.isNotEmpty()) {
                                                CadrePrepThemeTokens.semanticColors.successContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                        ) {
                                            Text(
                                                text = if (group.officialBlueprints.isNotEmpty()) {
                                                    "${group.officialBlueprints.size} Verified"
                                                } else {
                                                    "Pattern Unverified"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (group.officialBlueprints.isNotEmpty()) {
                                                    CadrePrepThemeTokens.semanticColors.success
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }

                                    if (group.officialBlueprints.isEmpty()) {
                                        Text(
                                            text = stringResource(R.string.mock_pattern_unverified_cta),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("mock_hub_unverified_notice_${group.authority.id}"),
                                        )
                                        SecondaryActionButton(
                                            text = "Custom Simulation (${group.authority.shortName})",
                                            onClick = {
                                                onCreateCustomMock(
                                                    group.authority.id,
                                                    group.exams.firstOrNull()?.id,
                                                )
                                            },
                                            enabled = uiState.availableQuestionCount > 0,
                                            testTag = "mock_hub_custom_for_${group.authority.id}",
                                        )
                                    } else {
                                        group.officialBlueprints.forEach { bp ->
                                            MockBlueprintCard(
                                                blueprint = bp,
                                                isOfficialVerified = true,
                                                enabled = uiState.availableQuestionCount > 0,
                                                onClick = { onOpenBriefing(bp.blueprintId) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    } else if (uiState.customBlueprints.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No matching mock blueprints",
                                message = "Try clearing your search or switching back to All Authorities.",
                                actionLabel = "Clear Filters",
                                actionTestTag = "mock_hub_clear_filters_button",
                                onActionClick = viewModel::clearFilters,
                            )
                        }
                    }

                    item {
                        SecondaryActionButton(
                            text = if (uiState.completedAttemptCount > 0) {
                                "View Mock History (${uiState.completedAttemptCount} completed)"
                            } else {
                                "Open Mock History"
                            },
                            leadingIcon = Icons.Outlined.History,
                            onClick = onOpenHistory,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "mock_hub_open_history_footer_button",
                        )
                    }

                    item {
                        DisclaimerBanner(text = stringResource(R.string.disclaimer_non_affiliation_short))
                    }
                }
            }
        }
    }
}

@Composable
private fun MockBlueprintCard(
    blueprint: MockExamBlueprint,
    isOfficialVerified: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mock_blueprint_card_${blueprint.blueprintId}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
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
                    text = blueprint.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isOfficialVerified) {
                        CadrePrepThemeTokens.semanticColors.successContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Text(
                        text = if (isOfficialVerified) "Official Verified" else "Custom Simulation",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isOfficialVerified) {
                            CadrePrepThemeTokens.semanticColors.success
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                text = "${blueprint.totalQuestions} Qs • ${formatDurationHuman(blueprint.durationSeconds)} • +${formatBigDecimalCompact(blueprint.defaultPositiveMarks)} / -${formatBigDecimalCompact(blueprint.defaultNegativeMarks)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = blueprint.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            PrimaryActionButton(
                text = "Review Rules & Start",
                onClick = onClick,
                enabled = enabled,
                testTag = "mock_blueprint_launch_${blueprint.blueprintId}",
            )
        }
    }
}
