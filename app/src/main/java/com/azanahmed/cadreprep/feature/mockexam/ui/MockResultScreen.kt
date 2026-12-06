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
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RateReview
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
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPassStatus
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockResultViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatBigDecimalCompact
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatDurationHuman

@Composable
fun MockResultScreen(
    viewModel: MockResultViewModel,
    onNavigateBack: () -> Unit,
    onReviewAnswers: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onDoneToHub: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_result_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Mock Result",
                subtitle = uiState.attempt?.title,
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
                LoadingStateView(message = "Calculating exact score breakdown...")
            } else {
                val attempt = uiState.attempt
                val result = uiState.result
                if (attempt == null || result == null) {
                    EmptyStateView(
                        title = "Mock Result Not Found",
                        message = "This examination result is unavailable.",
                        actionLabel = "Back to Mocks",
                        onActionClick = onDoneToHub,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .testTag("mock_result_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (attempt.isDevelopmentSimulation) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mock_result_dev_banner"),
                                    shape = MaterialTheme.shapes.medium,
                                    color = CadrePrepThemeTokens.semanticColors.warningContainer,
                                ) {
                                    Text(
                                        text = stringResource(R.string.mock_debug_simulation_notice),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_result_summary_card"),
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
                                            color = if (result.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                CadrePrepThemeTokens.semanticColors.warningContainer
                                            } else {
                                                MaterialTheme.colorScheme.primaryContainer
                                            },
                                        ) {
                                            Text(
                                                text = if (result.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                    "Auto-Submitted (Time Expired)"
                                                } else {
                                                    "Submitted Manually"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (result.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                                    CadrePrepThemeTokens.semanticColors.warning
                                                } else {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                },
                                                modifier = Modifier
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                                    .testTag("mock_result_status_badge"),
                                            )
                                        }
                                        if (result.passStatus != MockPassStatus.NOT_CONFIGURED) {
                                            Surface(
                                                shape = MaterialTheme.shapes.small,
                                                color = if (result.passStatus == MockPassStatus.PASSED) {
                                                    CadrePrepThemeTokens.semanticColors.successContainer
                                                } else {
                                                    MaterialTheme.colorScheme.errorContainer
                                                },
                                            ) {
                                                Text(
                                                    text = if (result.passStatus == MockPassStatus.PASSED) {
                                                        "Threshold Met (${formatBigDecimalCompact(result.passingPercentage!!)}%)"
                                                    } else {
                                                        "Below Threshold (${formatBigDecimalCompact(result.passingPercentage!!)}%)"
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (result.passStatus == MockPassStatus.PASSED) {
                                                        CadrePrepThemeTokens.semanticColors.success
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = "${formatBigDecimalCompact(result.netScore)} / ${formatBigDecimalCompact(result.maxScore)} Marks (${formatBigDecimalCompact(result.overallPercentage)}%)",
                                        style = MaterialTheme.typography.headlineSmall.copy(
                                            fontFeatureSettings = "tnum",
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("mock_result_net_score"),
                                    )
                                    ResultMetricRow(
                                        label = "Attempted Accuracy",
                                        value = result.attemptedAccuracyPercentage?.let {
                                            "${formatBigDecimalCompact(it)}% (${result.correctCount}/${result.answeredCount})"
                                        } ?: "N/A (0 attempted)",
                                    )
                                    ResultMetricRow(
                                        label = "Correct (+)",
                                        value = "${result.correctCount} (+${formatBigDecimalCompact(result.positiveMarksEarned)})",
                                    )
                                    ResultMetricRow(
                                        label = "Incorrect (-)",
                                        value = "${result.incorrectCount} (-${formatBigDecimalCompact(result.negativeMarksDeducted)})",
                                    )
                                    ResultMetricRow("Unanswered", "${result.unansweredCount}")
                                    ResultMetricRow("Marked for Review", "${result.markedForReviewCount}")
                                    ResultMetricRow(
                                        "Time Used",
                                        "${formatDurationHuman(result.timeUsedSeconds)} / ${formatDurationHuman(result.durationSeconds)}",
                                    )
                                }
                            }
                        }

                        if (result.sectionScores.isNotEmpty()) {
                            item {
                                SectionHeader(title = "Section Breakdown")
                            }
                            items(result.sectionScores, key = { it.sectionIndex }) { sec ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = sec.sectionTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${formatBigDecimalCompact(sec.netScore)} / ${formatBigDecimalCompact(sec.maxScore)}",
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Text(
                                            text = "Correct: ${sec.correctCount} (+${formatBigDecimalCompact(sec.positiveMarksEarned)}) • Wrong: ${sec.incorrectCount} (-${formatBigDecimalCompact(sec.negativeMarksDeducted)}) • Unanswered: ${sec.unansweredCount}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            PrimaryActionButton(
                                text = "Review Answers & Explanations",
                                leadingIcon = Icons.Outlined.RateReview,
                                onClick = { onReviewAnswers(attempt.attemptId) },
                                testTag = "mock_result_review_button",
                            )
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SecondaryActionButton(
                                    text = "Mock History",
                                    leadingIcon = Icons.Outlined.History,
                                    onClick = onOpenHistory,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mock_result_history_button",
                                )
                                SecondaryActionButton(
                                    text = "Back to Mocks",
                                    onClick = onDoneToHub,
                                    modifier = Modifier.weight(1f),
                                    testTag = "mock_result_done_button",
                                )
                            }
                        }
                        item {
                            DisclaimerBanner(text = stringResource(R.string.mock_honest_result_notice))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
