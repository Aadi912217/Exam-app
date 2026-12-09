package com.azanahmed.cadreprep.feature.practice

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.PracticeReviewFilter
import com.azanahmed.cadreprep.core.model.PracticeReviewItem
import com.azanahmed.cadreprep.core.model.Question

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeResultScreen(
    viewModel: PracticeResultViewModel,
    onNavigateBack: () -> Unit,
    onDoneToHub: () -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onAskAiTutor: (question: Question, selectedOptionId: String?) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("practice_result_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CadrePrepTopBar(
                title = "Session Result",
                subtitle = uiState.detail?.session?.title,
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
            val detail = uiState.detail
            when {
                uiState.isLoading -> {
                    LoadingStateView(message = "Loading session results...")
                }
                detail == null -> {
                    EmptyStateView(
                        title = "Session not found",
                        message = "This session record could not be found.",
                        actionLabel = "Back",
                        onActionClick = onNavigateBack,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> {
                    val session = detail.session
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 800.dp)
                            .testTag("result_review_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("result_summary_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Text(
                                        text = "${session.accuracyPercent}% Accuracy",
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.testTag("result_accuracy_text"),
                                    )
                                    Text(
                                        text = "${session.practiceMode.title} • ${session.feedbackMode.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ResultStatPill("Total", "${session.totalQuestions}", Modifier.weight(1f))
                                        ResultStatPill("Correct", "${session.correctCount}", Modifier.weight(1f))
                                        ResultStatPill("Incorrect", "${session.wrongCount}", Modifier.weight(1f))
                                        ResultStatPill("Skipped", "${session.unansweredCount}", Modifier.weight(1f))
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = "Total Time: ${formatDurationMs(session.accumulatedTimeMs)}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                        Text(
                                            text = "Avg / Answered: ${formatDurationMs(detail.averageTimePerAnsweredMs)}",
                                            style = MaterialTheme.typography.labelLarge.copy(
                                                fontFeatureSettings = "tnum",
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Answer Review",
                                subtitle = "Zero negative marking • Tap bookmark or report on any question",
                            )
                        }

                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                PracticeReviewFilter.entries.forEach { filter ->
                                    SelectionChip(
                                        label = filter.label,
                                        selected = uiState.selectedFilter == filter,
                                        onClick = { viewModel.selectFilter(filter) },
                                        testTag = "result_filter_${filter.name}",
                                    )
                                }
                            }
                        }

                        if (uiState.filteredItems.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = "No questions in this filter",
                                    message = "Switch filter tabs to review the rest of your session.",
                                )
                            }
                        } else {
                            items(
                                items = uiState.filteredItems,
                                key = { it.question.questionId },
                            ) { item ->
                                ResultQuestionReviewCard(
                                    item = item,
                                    aiTutorEnabled = aiTutorEnabled,
                                    onToggleBookmark = {
                                        viewModel.toggleBookmark(item.question.questionId)
                                    },
                                    onReport = { viewModel.openReportDialog(item.question) },
                                    onAskAi = {
                                        onAskAiTutor(item.question, item.answer?.selectedOptionId)
                                    },
                                )
                            }
                        }

                        item {
                            PrimaryActionButton(
                                text = "Back to Practice Hub",
                                onClick = onDoneToHub,
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "result_done_button",
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.reportTargetQuestion?.let { question ->
        ReportQuestionDialog(
            question = question,
            isSubmitting = uiState.isSubmittingReport,
            errorMessage = uiState.reportErrorMessage,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = viewModel::submitReport,
        )
    }
}

@Composable
private fun ResultStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ResultQuestionReviewCard(
    item: PracticeReviewItem,
    aiTutorEnabled: Boolean,
    onToggleBookmark: () -> Unit,
    onReport: () -> Unit,
    onAskAi: () -> Unit,
) {
    val question = item.question
    val answer = item.answer
    val statusLabel = when {
        answer == null -> "Unanswered"
        answer.isCorrect -> "Correct"
        else -> "Incorrect"
    }
    val statusContainerColor = when {
        answer == null -> MaterialTheme.colorScheme.surfaceVariant
        answer.isCorrect -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val statusContentColor = when {
        answer == null -> MaterialTheme.colorScheme.onSurfaceVariant
        answer.isCorrect -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onErrorContainer
    }

    val selectedOption = answer?.let { ans ->
        question.options.firstOrNull { it.optionId == ans.selectedOptionId }
    }
    val correctOption = question.options.firstOrNull { it.optionId == question.correctOptionId }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("result_item_${question.questionId}"),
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Q${item.orderIndex + 1}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = statusContainerColor,
                    ) {
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = statusContentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("result_bookmark_${question.questionId}"),
                    ) {
                        Icon(
                            imageVector = if (item.isBookmarked) {
                                Icons.Outlined.BookmarkAdded
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = "Toggle bookmark",
                        )
                    }
                    IconButton(
                        onClick = onReport,
                        modifier = Modifier.testTag("result_report_${question.questionId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = "Report question",
                        )
                    }
                }
            }

            Text(
                text = "${question.subjectName.ifEmpty { question.subjectId }} • ${question.topicName.ifEmpty { question.topicId }} • ${question.difficulty.label}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Text(
                text = question.statement,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Text(
                text = "Your Answer: ${
                    if (selectedOption != null) "${selectedOption.label}. ${selectedOption.text}" else "Not answered"
                }",
                style = MaterialTheme.typography.bodySmall,
                color = if (answer?.isCorrect == true) {
                    MaterialTheme.colorScheme.primary
                } else if (answer != null) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )

            if (correctOption != null) {
                Text(
                    text = "Correct Answer: ${correctOption.label}. ${correctOption.text}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Text(
                text = question.explanation,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (question.distractorExplanation.isNotBlank()) {
                Text(
                    text = "Distractors: ${question.distractorExplanation}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Text(
                text = "Source: ${question.sourceTitle} (${question.sourceReference})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (aiTutorEnabled) {
                OutlinedButton(
                    onClick = onAskAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("result_ask_ai_${question.questionId}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text("Ask AI Tutor")
                }
            }
        }
    }
}
