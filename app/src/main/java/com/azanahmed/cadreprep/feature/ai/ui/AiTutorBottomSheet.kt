package com.azanahmed.cadreprep.feature.ai.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.AiPolicyConstants
import com.azanahmed.cadreprep.feature.ai.domain.AiErrorKind
import com.azanahmed.cadreprep.feature.ai.domain.AiQuickPrompt
import com.azanahmed.cadreprep.feature.ai.domain.AiStreamState
import com.azanahmed.cadreprep.feature.ai.domain.AiTurnRole
import com.azanahmed.cadreprep.feature.ai.presentation.AiQuestionTutorViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiTutorBottomSheet(
    viewModel: AiQuestionTutorViewModel,
    onOpenSettings: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    if (!uiState.isSheetVisible) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = viewModel::closeSheet,
        sheetState = sheetState,
        modifier = Modifier.testTag("ai_tutor_bottom_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Column {
                        Text(
                            text = stringResource(R.string.ai_tutor_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        uiState.questionContext?.let { ctx ->
                            Text(
                                text = "${ctx.subjectName} • ${ctx.topicName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                IconButton(
                    onClick = viewModel::closeSheet,
                    modifier = Modifier.testTag("ai_tutor_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Close AI Tutor",
                    )
                }
            }

            DisclaimerBanner(
                text = stringResource(R.string.ai_tutor_disclaimer),
                testTag = "ai_tutor_disclaimer_banner",
            )

            // Quick Prompt Chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                AiQuickPrompt.entries.forEach { preset ->
                    SelectionChip(
                        label = preset.label,
                        selected = uiState.activePreset == preset,
                        onClick = { viewModel.selectQuickPrompt(preset) },
                        testTag = "ai_quick_prompt_${preset.name}",
                    )
                }
            }

            // Scrollable Conversation History
            if (uiState.conversationTurns.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .verticalScroll(rememberScrollState())
                        .testTag("ai_tutor_conversation_scroll"),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    uiState.conversationTurns.forEach { turn ->
                        val isUser = turn.role == AiTurnRole.USER
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isUser) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = if (isUser) "You" else "AI Tutor",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isUser) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                )
                                Text(
                                    text = turn.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            // Active Stream / Error Area (always visible without scrolling)
            when (val stream = uiState.streamState) {
                AiStreamState.Idle -> Unit
                AiStreamState.Loading -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_tutor_streaming_card"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Text(
                                    text = "Generating grounded explanation...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(
                                onClick = viewModel::cancelGeneration,
                                modifier = Modifier.testTag("ai_tutor_cancel_button"),
                            ) {
                                Text("Cancel")
                            }
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_tutor_streaming_card"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(12.dp)
                                .heightIn(max = 160.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "AI Tutor (streaming...)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                TextButton(
                                    onClick = viewModel::cancelGeneration,
                                    modifier = Modifier.testTag("ai_tutor_cancel_button"),
                                ) {
                                    Text("Cancel")
                                }
                            }
                            Text(
                                text = stream.partialText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
                is AiStreamState.Success -> Unit
                is AiStreamState.Error -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_tutor_error_card"),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = stream.failure.userMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("ai_tutor_error_message"),
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (stream.failure.kind == AiErrorKind.AI_DISABLED) {
                                    OutlinedButton(
                                        onClick = {
                                            viewModel.closeSheet()
                                            onOpenSettings()
                                        },
                                        modifier = Modifier.testTag("ai_tutor_open_settings_button"),
                                    ) {
                                        Text("Open Settings")
                                    }
                                } else if (stream.failure.kind != AiErrorKind.POLICY_BLOCKED) {
                                    OutlinedButton(
                                        onClick = viewModel::retryLast,
                                        modifier = Modifier.testTag("ai_tutor_retry_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 4.dp),
                                        )
                                        Text("Retry")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val hasModelResponse = uiState.conversationTurns.any { it.role == AiTurnRole.MODEL }
            if (hasModelResponse && !uiState.isBusy) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = viewModel::openReportDialog,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("ai_tutor_report_output_button"),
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

            uiState.reportStatusMessage?.let { status ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ai_tutor_report_status"),
                ) {
                    Text(
                        text = status,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            // Follow-up Input
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = uiState.followUpInput,
                    onValueChange = viewModel::updateFollowUpInput,
                    enabled = !uiState.isBusy && uiState.questionContext != null,
                    placeholder = { Text("Ask a follow-up question...") },
                    supportingText = {
                        Text("${uiState.followUpInput.length}/${AiPolicyConstants.MAX_FOLLOW_UP_CHARS}")
                    },
                    maxLines = 3,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_followup_input"),
                )
                Button(
                    onClick = viewModel::submitFollowUp,
                    enabled = !uiState.isBusy && uiState.followUpInput.isNotBlank() && uiState.questionContext != null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("ai_followup_send_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Send,
                        contentDescription = "Send follow-up question",
                    )
                }
            }
        }
    }

    if (uiState.showConsentDialog) {
        AiConsentModal(
            onAccept = viewModel::acceptConsentAndContinue,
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
