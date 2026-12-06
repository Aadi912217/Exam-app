package com.azanahmed.cadreprep.feature.mockexam.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OutlinedFlag
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.QuestionOption
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockRunnerEvent
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockRunnerViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatCountdownMmSs

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MockRunnerScreen(
    viewModel: MockRunnerViewModel,
    onNavigateToResult: (String) -> Unit,
    onExitForLater: () -> Unit,
    modifier: Modifier = Modifier,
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
                is MockRunnerEvent.AttemptFinalized -> onNavigateToResult(event.attemptId)
                MockRunnerEvent.ExitedForLater -> onExitForLater()
                is MockRunnerEvent.SnackbarMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    BackHandler(enabled = uiState.attempt != null) {
        viewModel.requestExit()
    }

    val attempt = uiState.attempt
    val currentQuestion = uiState.currentQuestion

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_runner_screen"),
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
                            onClick = viewModel::requestExit,
                            modifier = Modifier.testTag("mock_runner_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                contentDescription = "Exit or pause examination",
                            )
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = attempt?.title ?: "Mock Examination",
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                            )
                            if (attempt != null && uiState.questions.isNotEmpty()) {
                                val secText = currentQuestion?.sectionTitle?.takeIf { uiState.sections.size > 1 }
                                Text(
                                    text = buildString {
                                        append("Q ${uiState.currentIndex + 1}/${uiState.questions.size}")
                                        if (secText != null) {
                                            append(" • $secText")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.testTag("mock_runner_progress_label"),
                                )
                            }
                        }
                    },
                    actions = {
                        if (attempt != null) {
                            val isCriticalTime = uiState.remainingMs in 1L..59_999L
                            val isLowTime = uiState.remainingMs in 60_000L..299_999L
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = when {
                                    isCriticalTime -> MaterialTheme.colorScheme.errorContainer
                                    isLowTime -> CadrePrepThemeTokens.semanticColors.warningContainer
                                    else -> MaterialTheme.colorScheme.primaryContainer
                                },
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .testTag("mock_runner_timer_badge"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Timer,
                                        contentDescription = null,
                                        tint = when {
                                            isCriticalTime -> MaterialTheme.colorScheme.error
                                            isLowTime -> CadrePrepThemeTokens.semanticColors.warning
                                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                    )
                                    Text(
                                        text = formatCountdownMmSs(uiState.remainingMs),
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontFeatureSettings = "tnum",
                                            fontWeight = FontWeight.Bold,
                                        ),
                                        color = when {
                                            isCriticalTime -> MaterialTheme.colorScheme.error
                                            isLowTime -> CadrePrepThemeTokens.semanticColors.warning
                                            else -> MaterialTheme.colorScheme.onPrimaryContainer
                                        },
                                        modifier = Modifier.testTag("mock_runner_timer_text"),
                                    )
                                }
                            }
                            IconButton(
                                onClick = viewModel::openPalette,
                                modifier = Modifier.testTag("mock_runner_palette_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = "Open Question Palette",
                                )
                            }
                            TextButton(
                                onClick = viewModel::requestSubmit,
                                modifier = Modifier.testTag("mock_runner_submit_button"),
                            ) {
                                Text("Submit")
                            }
                        }
                    },
                )
                if (uiState.questions.isNotEmpty()) {
                    LinearProgressIndicator(
                        progress = { (uiState.currentIndex + 1).toFloat() / uiState.questions.size.toFloat() },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        bottomBar = {
            if (attempt != null && currentQuestion != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.testTag("mock_runner_bottom_controls"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = viewModel::previousQuestion,
                            enabled = uiState.currentIndex > 0,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mock_runner_previous_button"),
                        ) {
                            Text("Prev")
                        }
                        OutlinedButton(
                            onClick = viewModel::clearCurrentAnswer,
                            enabled = currentQuestion.answer?.selectedOptionId != null,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("mock_runner_clear_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Backspace,
                                contentDescription = null,
                                modifier = Modifier.padding(end = 4.dp),
                            )
                            Text("Clear")
                        }
                        if (uiState.currentIndex < uiState.questions.lastIndex) {
                            Button(
                                onClick = viewModel::nextQuestion,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("mock_runner_next_button"),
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
                                onClick = viewModel::requestSubmit,
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("mock_runner_submit_bottom_button"),
                            ) {
                                Text("Submit")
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
            if (uiState.isLoading) {
                LoadingStateView(message = "Loading examination workspace...")
            } else if (attempt == null || currentQuestion == null) {
                EmptyStateView(
                    title = "Mock Attempt Unavailable",
                    message = "This examination attempt is no longer available.",
                    actionLabel = "Go Back",
                    onActionClick = onExitForLater,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                val isMarked = currentQuestion.paletteState == MockPaletteState.MARKED ||
                    currentQuestion.paletteState == MockPaletteState.ANSWERED_AND_MARKED
                val selectedOptionId = currentQuestion.answer?.selectedOptionId

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("mock_runner_content"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (attempt.isDevelopmentSimulation) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.small,
                                color = CadrePrepThemeTokens.semanticColors.warningContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.mock_debug_simulation_notice),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    uiState.clockAnomalyWarning?.let { warning ->
                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_runner_clock_warning"),
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.errorContainer,
                            ) {
                                Text(
                                    text = warning,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                ) {
                                    Text(
                                        text = currentQuestion.sectionTitle,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = viewModel::toggleMarkForReview,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("mock_runner_mark_button"),
                                border = BorderStroke(
                                    1.dp,
                                    if (isMarked) {
                                        CadrePrepThemeTokens.semanticColors.warning
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                            ) {
                                Icon(
                                    imageVector = if (isMarked) Icons.Outlined.Flag else Icons.Outlined.OutlinedFlag,
                                    contentDescription = null,
                                    tint = if (isMarked) {
                                        CadrePrepThemeTokens.semanticColors.warning
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(end = 6.dp),
                                )
                                Text(if (isMarked) "Marked" else "Mark for Review")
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
                            Text(
                                text = currentQuestion.question.statement,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .padding(18.dp)
                                    .testTag("mock_runner_question_statement"),
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            currentQuestion.question.options.forEach { option ->
                                MockOptionCard(
                                    option = option,
                                    isSelected = selectedOptionId == option.optionId,
                                    onClick = { viewModel.selectOption(option.optionId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (uiState.showPaletteSheet) {
        QuestionPaletteSheet(
            questions = uiState.questions,
            sections = uiState.sections,
            currentIndex = uiState.currentIndex,
            selectedSectionFilter = uiState.paletteSectionFilter,
            answeredCount = uiState.answeredCount,
            unvisitedCount = uiState.unvisitedCount,
            markedCount = uiState.markedCount,
            answeredAndMarkedCount = uiState.answeredAndMarkedCount,
            onSelectSectionFilter = viewModel::selectPaletteSectionFilter,
            onJumpToQuestion = viewModel::jumpToQuestion,
            onDismiss = viewModel::dismissPalette,
        )
    }

    if (uiState.showExitDialog && attempt != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissExitDialog,
            modifier = Modifier.testTag("mock_runner_exit_dialog"),
            title = { Text("Leave Examination?") },
            text = {
                Text(
                    if (attempt.allowPauseExit) {
                        "Your examination timer continues running toward your deadline while you leave this screen. If time expires before you return, your answers will auto-submit."
                    } else {
                        "This examination blueprint does not allow pausing once started. You can continue the exam or submit it now."
                    },
                )
            },
            confirmButton = {
                if (attempt.allowPauseExit) {
                    TextButton(
                        onClick = viewModel::confirmExitForLater,
                        modifier = Modifier.testTag("mock_runner_confirm_exit_button"),
                    ) {
                        Text("Save & Exit")
                    }
                } else {
                    TextButton(
                        onClick = {
                            viewModel.dismissExitDialog()
                            viewModel.requestSubmit()
                        },
                        modifier = Modifier.testTag("mock_runner_exit_to_submit_button"),
                    ) {
                        Text("Submit Exam")
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissExitDialog,
                    modifier = Modifier.testTag("mock_runner_cancel_exit_button"),
                ) {
                    Text("Continue Exam")
                }
            },
        )
    }

    if (uiState.showSubmitDialog) {
        AlertDialog(
            onDismissRequest = viewModel::dismissSubmitDialog,
            modifier = Modifier.testTag("mock_runner_submit_dialog"),
            title = { Text("Submit Mock Examination?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Once submitted, answers cannot be edited.")
                    Text("Answered: ${uiState.answeredCount}")
                    Text("Unanswered: ${uiState.unansweredCount}")
                    Text("Marked for Review: ${uiState.totalMarkedForReviewCount}")
                    Text("Remaining Time: ${formatCountdownMmSs(uiState.remainingMs)}")
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmSubmit,
                    modifier = Modifier.testTag("mock_runner_confirm_submit_button"),
                ) {
                    Text("Confirm Submit")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissSubmitDialog,
                    modifier = Modifier.testTag("mock_runner_cancel_submit_button"),
                ) {
                    Text("Return to Exam")
                }
            },
        )
    }
}

@Composable
private fun MockOptionCard(
    option: QuestionOption,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag("mock_runner_option_${option.label.lowercase(java.util.Locale.ROOT)}")
            .semantics { selected = isSelected },
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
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
                    style = MaterialTheme.typography.labelLarge,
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
