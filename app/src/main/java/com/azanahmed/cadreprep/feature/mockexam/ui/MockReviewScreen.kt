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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState
import com.azanahmed.cadreprep.feature.mockexam.domain.MockReviewFilter
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockReviewEvent
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockReviewViewModel
import com.azanahmed.cadreprep.feature.practice.ReportQuestionDialog

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MockReviewScreen(
    viewModel: MockReviewViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onAskAiTutor: (question: Question, selectedOptionId: String?) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MockReviewEvent.SnackbarMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_review_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CadrePrepTopBar(
                title = "Review Answers",
                subtitle = uiState.detail?.attempt?.title,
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
                LoadingStateView(message = "Loading solutions and explanations...")
            } else if (uiState.detail == null) {
                EmptyStateView(
                    title = "Review Unavailable",
                    message = "This mock attempt could not be loaded.",
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("mock_review_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MockReviewFilter.entries, key = { it.name }) { filter ->
                                FilterChip(
                                    selected = uiState.selectedFilter == filter,
                                    onClick = { viewModel.selectFilter(filter) },
                                    label = { Text(filter.label) },
                                    modifier = Modifier.testTag("mock_review_filter_${filter.name}"),
                                )
                            }
                        }
                    }

                    if (uiState.filteredQuestions.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No questions match '${uiState.selectedFilter.label}'",
                                message = "Try switching to another filter chip above.",
                            )
                        }
                    } else {
                        items(uiState.filteredQuestions, key = { it.question.questionId }) { item ->
                            MockReviewCard(
                                item = item,
                                aiTutorEnabled = aiTutorEnabled,
                                onToggleBookmark = { viewModel.toggleBookmark(item.question.questionId) },
                                onReportClick = { viewModel.openReportDialog(item) },
                                onAskAiClick = {
                                    onAskAiTutor(item.question, item.answer?.selectedOptionId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    uiState.reportingQuestion?.let { target ->
        ReportQuestionDialog(
            question = target.question,
            isSubmitting = uiState.isSubmittingReport,
            errorMessage = uiState.reportErrorMessage,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = viewModel::submitReport,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MockReviewCard(
    item: MockAttemptQuestion,
    aiTutorEnabled: Boolean,
    onToggleBookmark: () -> Unit,
    onReportClick: () -> Unit,
    onAskAiClick: () -> Unit,
) {
    val selectedId = item.answer?.selectedOptionId
    val isCorrect = selectedId != null && selectedId == item.question.correctOptionId
    val statusLabel = when {
        selectedId == null -> "Unanswered"
        isCorrect -> "Correct"
        else -> "Incorrect"
    }
    val wasMarked = item.paletteState == MockPaletteState.MARKED ||
        item.paletteState == MockPaletteState.ANSWERED_AND_MARKED

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mock_review_card_${item.orderIndex + 1}"),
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = when {
                            selectedId == null -> MaterialTheme.colorScheme.surfaceVariant
                            isCorrect -> CadrePrepThemeTokens.semanticColors.successContainer
                            else -> MaterialTheme.colorScheme.errorContainer
                        },
                    ) {
                        Text(
                            text = "Q${item.orderIndex + 1} • $statusLabel",
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                selectedId == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                isCorrect -> CadrePrepThemeTokens.semanticColors.success
                                else -> MaterialTheme.colorScheme.onErrorContainer
                            },
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    if (wasMarked) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = CadrePrepThemeTokens.semanticColors.warningContainer,
                        ) {
                            Text(
                                text = "Marked for Review",
                                style = MaterialTheme.typography.labelSmall,
                                color = CadrePrepThemeTokens.semanticColors.warning,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                Row {
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier.testTag("mock_review_bookmark_${item.question.questionId}"),
                    ) {
                        Icon(
                            imageVector = if (item.isBookmarked) {
                                Icons.Outlined.BookmarkAdded
                            } else {
                                Icons.Outlined.BookmarkBorder
                            },
                            contentDescription = if (item.isBookmarked) {
                                "Remove bookmark"
                            } else {
                                "Bookmark question"
                            },
                            tint = if (item.isBookmarked) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    IconButton(
                        onClick = onReportClick,
                        modifier = Modifier.testTag("mock_review_report_${item.question.questionId}"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = "Report question issue",
                        )
                    }
                }
            }

            Text(
                text = item.question.statement,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                item.question.options.forEach { opt ->
                    val isKey = opt.optionId == item.question.correctOptionId
                    val isPicked = opt.optionId == selectedId
                    val bg = when {
                        isKey -> CadrePrepThemeTokens.semanticColors.successContainer.copy(alpha = 0.7f)
                        isPicked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    }
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = bg,
                    ) {
                        Text(
                            text = buildString {
                                append("${opt.label}. ${opt.text}")
                                if (isKey) append("  ✓ Correct")
                                else if (isPicked) append("  ✗ Your choice")
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        )
                    }
                }
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Explanation",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = item.question.explanation,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Distractor Note: ${item.question.distractorExplanation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Source: ${item.question.sourceTitle} (${item.question.sourceReference})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (aiTutorEnabled) {
                OutlinedButton(
                    onClick = onAskAiClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mock_review_ask_ai_${item.question.questionId}"),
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
