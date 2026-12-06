package com.azanahmed.cadreprep.feature.mockexam.ui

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
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockHistoryViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatBigDecimalCompact
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatCountdownMmSs
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatDurationHuman
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatMockDate

@Composable
fun MockHistoryScreen(
    viewModel: MockHistoryViewModel,
    onNavigateBack: () -> Unit,
    onResumeAttempt: (String) -> Unit,
    onOpenResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_history_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Mock History",
                subtitle = "Active & completed simulations",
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
                LoadingStateView(message = "Checking mock attempt records...")
            } else if (uiState.resumableAttempts.isEmpty() && uiState.completedAttempts.isEmpty()) {
                EmptyStateView(
                    title = "No mock examinations attempted yet",
                    message = "Start a custom simulation or verified mock exam from the Mocks tab to see your attempts here.",
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("mock_history_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (uiState.resumableAttempts.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Active / Resumable",
                                subtitle = "Expired attempts are automatically finalized before listing",
                            )
                        }
                        items(uiState.resumableAttempts, key = { it.attemptId }) { attempt ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_history_active_${attempt.attemptId}"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = attempt.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "Q${attempt.currentQuestionIndex + 1}/${attempt.totalQuestions} • Remaining ~ ${formatCountdownMmSs(attempt.lastKnownRemainingMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    PrimaryActionButton(
                                        text = "Resume",
                                        leadingIcon = Icons.Outlined.PlayArrow,
                                        onClick = { onResumeAttempt(attempt.attemptId) },
                                        testTag = "mock_history_resume_${attempt.attemptId}",
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.completedAttempts.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Completed Attempts",
                                subtitle = "${uiState.completedAttempts.size} local submission(s)",
                            )
                        }
                        items(uiState.completedAttempts, key = { it.attemptId }) { attempt ->
                            val netText = attempt.rawScore?.let { formatBigDecimalCompact(it) } ?: "0"
                            val maxText = attempt.maxScore?.let { formatBigDecimalCompact(it) } ?: "${attempt.totalQuestions}"
                            val pctText = attempt.percentageScore?.let { formatBigDecimalCompact(it) } ?: "0"
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_history_completed_${attempt.attemptId}"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                            text = attempt.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = if (attempt.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                CadrePrepThemeTokens.semanticColors.warningContainer
                                            } else {
                                                CadrePrepThemeTokens.semanticColors.successContainer
                                            },
                                        ) {
                                            Text(
                                                text = if (attempt.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                    "Auto-Submitted"
                                                } else {
                                                    "Submitted"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (attempt.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                    CadrePrepThemeTokens.semanticColors.warning
                                                } else {
                                                    CadrePrepThemeTokens.semanticColors.success
                                                },
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        text = "Score: $netText / $maxText ($pctText%) • ${attempt.correctCount}✓ ${attempt.incorrectCount}✗ ${attempt.unansweredCount}– • ${formatDurationHuman(attempt.timeUsedSeconds)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = formatMockDate(attempt.submittedAtEpochMs ?: attempt.createdAtEpochMs),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    SecondaryActionButton(
                                        text = "View Result",
                                        onClick = { onOpenResult(attempt.attemptId) },
                                        testTag = "mock_history_result_${attempt.attemptId}",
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
