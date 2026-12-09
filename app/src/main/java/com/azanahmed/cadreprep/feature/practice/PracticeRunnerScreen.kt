package com.azanahmed.cadreprep.feature.practice

import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.QuestionOption

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PracticeRunnerScreen(
    viewModel: PracticeRunnerViewModel,
    onNavigateToResult: (String) -> Unit,
    onExitForLater: () -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onAskAiTutor: (question: Question, selectedOptionId: String?) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePaused()
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResumed()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            viewModel.onLifecyclePaused()
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is PracticeRunnerEvent.SessionCompleted -> onNavigateToResult(event.sessionId)
                PracticeRunnerEvent.ExitedForLater -> onExitForLater()
                is PracticeRunnerEvent.SnackbarMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    BackHandler(enabled = uiState.session != null) {
        viewModel.onExitRequested()
    }

    val currentItem = uiState.currentItem
    val session = uiState.session

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("practice_runner_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        IconButton(
                            onClick = { viewModel.onExitRequested() },
                            modifier = Modifier.testTag("runner_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Pause and exit practice",
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = session?.title ?: "Practice Session",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                            )
                            if (session != null && uiState.items.isNotEmpty()) {
                                Text(
                                    text = "Question ${uiState.currentIndex + 1} of ${uiState.items.size} • ${formatDurationMs(uiState.elapsedTimeMs)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("runner_progress_timer_label"),
                                )
                            }
                        }
                    },
                    actions = {
                        if (currentItem != null) {
                            IconButton(
                                onClick = viewModel::toggleBookmarkCurrent,
                                modifier = Modifier.testTag("runner_bookmark_button"),
                            ) {
                                Icon(
                                    imageVector = if (currentItem.isBookmarked) {
                                        Icons.Outlined.BookmarkAdded
                                    } else {
                                        Icons.Outlined.BookmarkBorder
                                    },
                                    contentDescription = if (currentItem.isBookmarked) {
                                        "Remove bookmark"
                                    } else {
                                        "Bookmark question"
                                    },
                                    tint = if (currentItem.isBookmarked) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            IconButton(
                                onClick = viewModel::openReportDialog,
                                modifier = Modifier.testTag("runner_report_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Flag,
                                    contentDescription = "Report question issue",
                                )
                            }
                        }
                        if (session != null) {
                            TextButton(
                                onClick = viewModel::onFinishRequested,
                                modifier = Modifier.testTag("runner_finish_button"),
                            ) {
                                Text("Finish")
                            }
                        }
                    },
                )
                if (uiState.items.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { (uiState.currentIndex + 1).toFloat() / uiState.items.size.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        bottomBar = {
            if (session != null && currentItem != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.testTag("runner_bottom_controls"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = viewModel::previousQuestion,
                            enabled = uiState.currentIndex > 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("runner_previous_button"),
                        ) {
                            Text("Previous")
                        }
                        if (uiState.currentIndex < uiState.items.lastIndex) {
                            Button(
                                onClick = viewModel::nextQuestion,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("runner_next_button"),
                            ) {
                                Text("Next")
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.padding(start = 6.dp),
                                )
                            }
                        } else {
                            Button(
                                onClick = viewModel::onFinishRequested,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("runner_finish_session_button"),
                            ) {
                                Text("Finish Session")
                            }
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            when {
                uiState.isLoading -> {
                    LoadingStateView(message = "Restoring practice session...")
                }
                session == null || currentItem == null -> {
                    EmptyStateView(
                        title = "Practice session unavailable",
                        message = "This practice session could not be loaded.",
                        actionLabel = "Go Back",
                        onActionClick = onExitForLater,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                else -> {
                    val question = currentItem.question
                    val savedAnswer = currentItem.answer
                    val showImmediateFeedback = uiState.isFeedbackRevealedForCurrent

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                            .testTag("runner_question_container"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        if (question.isDevelopmentSample) {
                            item {
                                DisclaimerBanner(
                                    title = "Development Sample Content",
                                    text = "Development sample content — pending independent editorial review.",
                                    testTag = "runner_debug_sample_banner",
                                )
                            }
                        }

                        // Metadata chips
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                MetadataBadge(label = question.subjectName.ifEmpty { question.subjectId })
                                MetadataBadge(label = question.topicName.ifEmpty { question.topicId })
                                MetadataBadge(label = question.difficulty.label)
                                MetadataBadge(
                                    label = if (session.feedbackMode == FeedbackMode.IMMEDIATE) {
                                        "Immediate Feedback"
                                    } else {
                                        "Check at End"
                                    },
                                )
                                question.effectiveDateEpochMs?.let { effectiveDate ->
                                    MetadataBadge(label = "As of ${formatShortDate(effectiveDate)}")
                                }
                            }
                        }

                        // Question Statement
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Text(
                                    text = question.statement,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .padding(18.dp)
                                        .testTag("runner_question_statement"),
                                )
                            }
                        }

                        // 4 Options
                        items(question.options.size) { idx ->
                            val option = question.options[idx]
                            val isSelected = savedAnswer?.selectedOptionId == option.optionId
                            val isCorrectOption = option.optionId == question.correctOptionId
                            RunnerOptionCard(
                                option = option,
                                isSelected = isSelected,
                                isCorrectOption = isCorrectOption,
                                revealCorrectness = showImmediateFeedback,
                                enabled = !(session.feedbackMode == FeedbackMode.IMMEDIATE && savedAnswer != null),
                                onClick = { viewModel.selectOption(option.optionId) },
                            )
                        }

                        if (session.feedbackMode == FeedbackMode.CHECK_AT_END && savedAnswer != null) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    TextButton(
                                        onClick = viewModel::clearCurrentAnswer,
                                        modifier = Modifier.testTag("runner_clear_answer_button"),
                                    ) {
                                        Text("Clear Answer")
                                    }
                                }
                            }
                        }

                        // Immediate Explanation Panel
                        if (showImmediateFeedback && savedAnswer != null) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("runner_explanation_panel"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (savedAnswer.isCorrect) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                        } else {
                                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                        },
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (savedAnswer.isCorrect) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        },
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = if (savedAnswer.isCorrect) {
                                                    Icons.Outlined.CheckCircle
                                                } else {
                                                    Icons.Outlined.Close
                                                },
                                                contentDescription = null,
                                                tint = if (savedAnswer.isCorrect) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.error
                                                },
                                            )
                                            Text(
                                                text = if (savedAnswer.isCorrect) {
                                                    "Correct Answer"
                                                } else {
                                                    "Incorrect — Correct Option: ${
                                                        question.options.firstOrNull {
                                                            it.optionId == question.correctOptionId
                                                        }?.label.orEmpty()
                                                    }"
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                        }
                                        Text(
                                            text = question.explanation,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        if (question.distractorExplanation.isNotBlank()) {
                                            Text(
                                                text = "Why other options are incorrect: ${question.distractorExplanation}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "Reference: ${question.sourceTitle} (${question.sourceReference})",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (aiTutorEnabled) {
                                            OutlinedButton(
                                                onClick = { onAskAiTutor(question, savedAnswer.selectedOptionId) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("runner_ask_ai_button"),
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
                        }
                    }
                }
            }
        }
    }

    if (uiState.showFinishConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissFinishConfirmDialog,
            modifier = Modifier.testTag("runner_finish_dialog"),
            title = { Text("Finish Practice Session?") },
            text = {
                Text(
                    "You still have ${uiState.unansweredCount} unanswered question(s). Unanswered questions carry zero negative marks.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmFinishSession,
                    modifier = Modifier.testTag("runner_confirm_finish_button"),
                ) {
                    Text("Finish Anyway")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissFinishConfirmDialog,
                    modifier = Modifier.testTag("runner_cancel_finish_button"),
                ) {
                    Text("Keep Practicing")
                }
            },
        )
    }

    if (uiState.showExitConfirmDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExitConfirmDialog,
            modifier = Modifier.testTag("runner_exit_dialog"),
            title = { Text("Pause & Resume Later?") },
            text = {
                Text(
                    "Your current position (${uiState.currentIndex + 1} of ${uiState.items.size}) and saved answers are preserved offline so you can resume anytime.",
                )
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::confirmPauseAndExit,
                    modifier = Modifier.testTag("runner_confirm_exit_button"),
                ) {
                    Text("Save & Exit")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissExitConfirmDialog,
                    modifier = Modifier.testTag("runner_cancel_exit_button"),
                ) {
                    Text("Keep Practicing")
                }
            },
        )
    }

    if (uiState.showReportDialog && currentItem != null) {
        ReportQuestionDialog(
            question = currentItem.question,
            isSubmitting = uiState.isSubmittingReport,
            errorMessage = uiState.reportErrorMessage,
            onDismiss = viewModel::dismissReportDialog,
            onSubmit = viewModel::submitQuestionReport,
        )
    }
}

@Composable
private fun MetadataBadge(label: String) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun RunnerOptionCard(
    option: QuestionOption,
    isSelected: Boolean,
    isCorrectOption: Boolean,
    revealCorrectness: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = when {
        revealCorrectness && isCorrectOption ->
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        revealCorrectness && isSelected && !isCorrectOption ->
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
        isSelected -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = when {
        revealCorrectness && isCorrectOption -> MaterialTheme.colorScheme.primary
        revealCorrectness && isSelected && !isCorrectOption -> MaterialTheme.colorScheme.error
        isSelected -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Card(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { selected = isSelected }
            .testTag("runner_option_${option.optionId}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            disabledContainerColor = containerColor,
            contentColor = MaterialTheme.colorScheme.onSurface,
            disabledContentColor = MaterialTheme.colorScheme.onSurface,
        ),
        border = BorderStroke(if (isSelected || (revealCorrectness && isCorrectOption)) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                },
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Text(
                text = option.text,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        }
    }
}
