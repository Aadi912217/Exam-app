package com.azanahmed.cadreprep.feature.ai.ui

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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.feature.ai.presentation.AiTutorHubViewModel

@Composable
fun AiTutorHubScreen(
    viewModel: AiTutorHubViewModel,
    onNavigateBack: () -> Unit,
    onOpenStudyPlan: (focusSubjectId: String?) -> Unit,
    onOpenStudyMaterial: (subjectId: String?, topicId: String?) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.ai_tutor_title),
                subtitle = "Personalized study plans, concept notes & offline library",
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
                LoadingStateView(message = "Loading AI Study Assistant...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("ai_hub_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!uiState.aiTutorEnabled) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_hub_disabled_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "AI Study Assistant is Off",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_disabled_message),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                    )
                                    OutlinedButton(
                                        onClick = onOpenSettings,
                                        modifier = Modifier.testTag("ai_hub_open_settings_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text("Open Settings")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            text = "AI tools require an internet connection to generate new content. All saved plans and notes remain available offline on this device.",
                            testTag = "ai_hub_disclaimer_banner",
                        )
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CalendarMonth,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_study_plan_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "Build a 3 to 7 day structured revision plan from your weak topics, active mistakes (${uiState.activeMistakesCount}), and study budget.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PrimaryActionButton(
                                    text = "Create AI Study Plan",
                                    leadingIcon = Icons.Outlined.AutoAwesome,
                                    enabled = uiState.aiTutorEnabled,
                                    onClick = { onOpenStudyPlan(null) },
                                    testTag = "ai_hub_open_study_plan_button",
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = stringResource(R.string.ai_study_material_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "Generate structured topic revision sheets, step-by-step rules, or common exam traps and save them offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SecondaryActionButton(
                                    text = "Generate Topic Study Notes",
                                    leadingIcon = Icons.AutoMirrored.Outlined.MenuBook,
                                    enabled = uiState.aiTutorEnabled,
                                    onClick = { onOpenStudyMaterial(null, null) },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "ai_hub_open_study_material_button",
                                )
                            }
                        }
                    }

                    if (uiState.weakTopics.isNotEmpty() && uiState.aiTutorEnabled) {
                        item {
                            SectionHeader(
                                title = "Weak Topic Quick Notes",
                                subtitle = "Generate targeted revision sheets for your lowest-accuracy topics",
                            )
                        }
                        items(uiState.weakTopics, key = { it.topicId }) { weak ->
                            OutlinedButton(
                                onClick = { onOpenStudyMaterial(weak.subjectId, weak.topicId) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_hub_weak_topic_${weak.topicId}"),
                            ) {
                                Text("Generate Notes: ${weak.topicName} (${weak.subjectName})")
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Saved Offline AI Artifacts",
                            subtitle = "${uiState.savedPlans.size} study plan(s) • ${uiState.savedNotes.size} note sheet(s)",
                        )
                    }

                    val combinedSaved = uiState.savedPlans + uiState.savedNotes
                    if (combinedSaved.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Saved AI Plans or Notes Yet",
                                message = "Saved study plans and topic revision sheets appear here for offline reading.",
                                testTag = "ai_hub_saved_empty_state",
                            )
                        }
                    } else {
                        items(combinedSaved, key = { it.artifactId }) { artifact ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_hub_artifact_${artifact.artifactId}"),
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
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = artifact.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = artifact.summaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteArtifact(artifact.artifactId) },
                                        modifier = Modifier.testTag("ai_hub_delete_${artifact.artifactId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete saved AI artifact",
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
}
