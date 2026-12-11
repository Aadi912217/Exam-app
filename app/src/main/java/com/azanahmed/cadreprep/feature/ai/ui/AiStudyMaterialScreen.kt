package com.azanahmed.cadreprep.feature.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.feature.ai.domain.AiStreamState
import com.azanahmed.cadreprep.feature.ai.domain.StudyMaterialStyle
import com.azanahmed.cadreprep.feature.ai.presentation.AiStudyMaterialViewModel

@Composable
fun AiStudyMaterialScreen(
    viewModel: AiStudyMaterialViewModel,
    onNavigateBack: () -> Unit,
    onPracticeTopic: (subjectId: String, topicId: String) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("ai_study_material_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.ai_study_material_title),
                subtitle = "Structured topic revision notes for offline reading",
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
                LoadingStateView(message = "Loading subjects & topics...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 780.dp)
                        .testTag("ai_study_material_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!uiState.aiTutorEnabled) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_material_disabled_card"),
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
                            text = stringResource(R.string.ai_study_material_disclaimer),
                            testTag = "ai_material_disclaimer_banner",
                        )
                    }

                    if (uiState.selectedSubject?.supportsTemporalExpiry == true ||
                        uiState.selectedSavedNoteDetail?.supportsTemporalCaution == true
                    ) {
                        item {
                            DisclaimerBanner(
                                title = "Current Affairs Caution",
                                text = stringResource(R.string.ai_current_affairs_caution),
                                testTag = "ai_material_temporal_caution",
                            )
                        }
                    }

                    item {
                        SectionHeader(title = "Select Subject & Topic")
                    }

                    item {
                        LazyRow(
                            modifier = Modifier.testTag("ai_material_subject_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.subjects, key = { it.id }) { subject ->
                                SelectionChip(
                                    label = subject.name,
                                    selected = uiState.selectedSubject?.id == subject.id,
                                    onClick = { viewModel.selectSubject(subject.id) },
                                    testTag = "ai_material_subject_${subject.id}",
                                )
                            }
                        }
                    }

                    item {
                        LazyRow(
                            modifier = Modifier.testTag("ai_material_topic_row"),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(uiState.availableTopics, key = { it.id }) { topic ->
                                SelectionChip(
                                    label = topic.name,
                                    selected = uiState.selectedTopic?.id == topic.id,
                                    onClick = { viewModel.selectTopic(topic.id) },
                                    testTag = "ai_material_topic_${topic.id}",
                                )
                            }
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(StudyMaterialStyle.entries) { style ->
                                SelectionChip(
                                    label = style.label,
                                    selected = uiState.selectedStyle == style,
                                    onClick = { viewModel.selectStyle(style) },
                                    testTag = "ai_material_style_${style.name}",
                                )
                            }
                        }
                    }

                    item {
                        OutlinedTextField(
                            value = uiState.customFocusInput,
                            onValueChange = viewModel::updateCustomFocus,
                            label = { Text("Optional focus (e.g., compare constitutional articles)") },
                            supportingText = {
                                Text("${uiState.customFocusInput.length}/${AiPolicyConstants.MAX_FOLLOW_UP_CHARS}")
                            },
                            maxLines = 3,
                            enabled = !uiState.isGenerating,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ai_material_focus_input"),
                        )
                    }

                    item {
                        if (uiState.isGenerating) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PrimaryActionButton(
                                    text = "Generating Notes...",
                                    enabled = false,
                                    onClick = {},
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedButton(
                                    onClick = viewModel::cancelGeneration,
                                    modifier = Modifier.testTag("ai_material_cancel_button"),
                                ) {
                                    Text("Cancel")
                                }
                            }
                        } else {
                            PrimaryActionButton(
                                text = "Generate AI Study Notes",
                                leadingIcon = Icons.Outlined.AutoAwesome,
                                enabled = uiState.aiTutorEnabled && uiState.selectedTopic != null,
                                onClick = viewModel::generateNotes,
                                testTag = "ai_material_generate_button",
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
                                    .testTag("ai_material_status_banner"),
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

                    when (val stream = uiState.streamState) {
                        AiStreamState.Idle -> Unit
                        AiStreamState.Loading -> {
                            item {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.testTag("ai_material_streaming_card"),
                                ) {
                                    CircularProgressIndicator()
                                    Text("Generating study notes...")
                                }
                            }
                        }
                        is AiStreamState.Streaming -> {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_material_streaming_card"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                ) {
                                    Text(
                                        text = stream.partialText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.padding(16.dp),
                                    )
                                }
                            }
                        }
                        is AiStreamState.Error -> {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("ai_material_error_card"),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                ) {
                                    Text(
                                        text = stream.failure.userMessage,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                        is AiStreamState.Success -> Unit
                    }

                    val displayedNote = uiState.selectedSavedNoteDetail ?: uiState.generatedNote
                    val isNewlyGenerated = uiState.selectedSavedNoteDetail == null && uiState.generatedNote != null

                    if (displayedNote != null) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_material_result_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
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
                                        Text(
                                            text = displayedNote.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (!isNewlyGenerated) {
                                            TextButton(onClick = viewModel::closeSavedMaterialDetail) {
                                                Text("Close Saved")
                                            }
                                        }
                                    }
                                    Text(
                                        text = displayedNote.markdownBody,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        if (isNewlyGenerated) {
                                            OutlinedButton(
                                                onClick = viewModel::saveCurrentNote,
                                                enabled = !uiState.isSaving,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("ai_material_save_button"),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.BookmarkAdded,
                                                    contentDescription = null,
                                                    modifier = Modifier.padding(end = 6.dp),
                                                )
                                                Text("Save Offline")
                                            }
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                onPracticeTopic(displayedNote.subjectId, displayedNote.topicId)
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("ai_material_practice_topic_button"),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PlayArrow,
                                                contentDescription = null,
                                                modifier = Modifier.padding(end = 4.dp),
                                            )
                                            Text("Practice Topic")
                                        }
                                    }
                                    TextButton(
                                        onClick = viewModel::openReportDialog,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("ai_material_report_output_button"),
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
                    }

                    item {
                        SectionHeader(
                            title = "Saved Study Notes (${uiState.savedMaterials.size})",
                            subtitle = "Available offline anytime",
                        )
                    }

                    if (uiState.savedMaterials.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No Saved Study Notes",
                                message = "Generate notes for any topic and tap Save Offline to keep them in your local library.",
                                testTag = "ai_material_saved_empty_state",
                            )
                        }
                    } else {
                        items(uiState.savedMaterials, key = { it.artifactId }) { item ->
                            Card(
                                onClick = { viewModel.openSavedMaterial(item) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("ai_material_saved_item_${item.artifactId}"),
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
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = item.summaryText,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteSavedMaterial(item.artifactId) },
                                        modifier = Modifier.testTag("ai_material_delete_${item.artifactId}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete saved study notes",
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
