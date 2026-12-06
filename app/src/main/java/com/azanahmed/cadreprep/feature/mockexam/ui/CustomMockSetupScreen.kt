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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.feature.mockexam.presentation.CustomMockSetupEvent
import com.azanahmed.cadreprep.feature.mockexam.presentation.CustomMockSetupViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CustomMockSetupScreen(
    viewModel: CustomMockSetupViewModel,
    onNavigateBack: () -> Unit,
    onBlueprintCreated: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is CustomMockSetupEvent.BlueprintCreated -> onBlueprintCreated(event.blueprintId)
                is CustomMockSetupEvent.ErrorMessage -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("custom_mock_setup_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CadrePrepTopBar(
                title = "Custom Mock Simulation",
                subtitle = "Configure timing, question count & marking",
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
                LoadingStateView(message = "Loading simulation options...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .testTag("custom_mock_setup_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                        ) {
                            Text(
                                text = stringResource(R.string.mock_custom_simulation_notice),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (uiState.isDebugContentAllowed) {
                        item {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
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
                        OutlinedTextField(
                            value = uiState.title,
                            onValueChange = viewModel::updateTitle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_mock_title_input"),
                            singleLine = true,
                            label = { Text("Simulation Title") },
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Target Pathway (Optional)",
                                subtitle = "Link an authority for your personal history label",
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = uiState.selectedAuthorityId == null,
                                    onClick = { viewModel.selectAuthority(null, null) },
                                    label = { Text("General Practice") },
                                    modifier = Modifier.testTag("custom_mock_auth_general"),
                                )
                                uiState.authorities.forEach { auth ->
                                    val defaultExam = uiState.exams.firstOrNull { it.authorityId == auth.id }?.id
                                    FilterChip(
                                        selected = uiState.selectedAuthorityId == auth.id,
                                        onClick = { viewModel.selectAuthority(auth.id, defaultExam) },
                                        label = { Text(auth.shortName) },
                                        modifier = Modifier.testTag("custom_mock_auth_${auth.id}"),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Duration (Minutes)",
                                subtitle = "Presets or enter a custom positive duration",
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CustomMockSetupViewModel.DURATION_PRESETS.forEach { mins ->
                                    FilterChip(
                                        selected = uiState.durationMinutesInput == mins.toString(),
                                        onClick = { viewModel.selectDurationMinutes(mins) },
                                        label = { Text("$mins min") },
                                        modifier = Modifier.testTag("custom_mock_duration_$mins"),
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = uiState.durationMinutesInput,
                                onValueChange = viewModel::updateDurationInput,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_mock_duration_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text("Custom Duration (minutes)") },
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Number of Questions",
                                subtitle = "Unique questions available for current filters: ${uiState.availableMatchingCount}",
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CustomMockSetupViewModel.QUESTION_COUNT_PRESETS.forEach { count ->
                                    FilterChip(
                                        selected = uiState.questionCountInput == count.toString(),
                                        onClick = { viewModel.selectQuestionCount(count) },
                                        label = { Text("$count Qs") },
                                        modifier = Modifier.testTag("custom_mock_count_$count"),
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = uiState.questionCountInput,
                                onValueChange = viewModel::updateQuestionCountInput,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_mock_count_input"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                label = { Text("Question Count") },
                            )
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionHeader(
                                title = "Marking Scheme",
                                subtitle = "Exact decimal positive & negative marking rules",
                            )
                            Text(
                                text = "Marks per correct answer",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CustomMockSetupViewModel.POSITIVE_MARK_PRESETS.forEach { mark ->
                                    FilterChip(
                                        selected = uiState.positiveMarksInput == mark,
                                        onClick = { viewModel.selectPositiveMarks(mark) },
                                        label = { Text("+$mark") },
                                        modifier = Modifier.testTag("custom_mock_pos_$mark"),
                                    )
                                }
                            }
                            Text(
                                text = "Negative marks deducted per wrong answer",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CustomMockSetupViewModel.NEGATIVE_MARK_PRESETS.forEach { neg ->
                                    FilterChip(
                                        selected = uiState.negativeMarksInput == neg,
                                        onClick = { viewModel.selectNegativeMarks(neg) },
                                        label = { Text(if (neg == "0.00") "0 (None)" else "-$neg") },
                                        modifier = Modifier.testTag("custom_mock_neg_$neg"),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(
                                title = "Subjects",
                                subtitle = if (uiState.selectedSubjectIds.isEmpty()) {
                                    "All subjects included"
                                } else {
                                    "${uiState.selectedSubjectIds.size} subject(s) selected"
                                },
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = uiState.selectedSubjectIds.isEmpty(),
                                    onClick = viewModel::clearSubjects,
                                    label = { Text("All Subjects") },
                                    modifier = Modifier.testTag("custom_mock_subjects_all"),
                                )
                                uiState.subjects.forEach { subj ->
                                    FilterChip(
                                        selected = subj.id in uiState.selectedSubjectIds,
                                        onClick = { viewModel.toggleSubject(subj.id) },
                                        label = { Text(subj.name) },
                                        modifier = Modifier.testTag("custom_mock_subject_${subj.id}"),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionHeader(title = "Difficulty")
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FilterChip(
                                    selected = uiState.selectedDifficulty == null,
                                    onClick = { viewModel.selectDifficulty(null) },
                                    label = { Text("Mixed") },
                                    modifier = Modifier.testTag("custom_mock_diff_MIXED"),
                                )
                                Difficulty.entries.forEach { diff ->
                                    FilterChip(
                                        selected = uiState.selectedDifficulty == diff,
                                        onClick = { viewModel.selectDifficulty(diff) },
                                        label = { Text(diff.label) },
                                        modifier = Modifier.testTag("custom_mock_diff_${diff.name}"),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("custom_mock_availability_card"),
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Eligible Unique Questions Available: ${uiState.availableMatchingCount}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("custom_mock_matching_count"),
                                )
                                if (uiState.validationErrors.isNotEmpty()) {
                                    uiState.validationErrors.forEach { err ->
                                        Text(
                                            text = err,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.testTag("custom_mock_validation_error"),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item {
                        PrimaryActionButton(
                            text = if (uiState.isSaving) "Preparing Briefing..." else "Continue to Pre-Exam Briefing",
                            leadingIcon = Icons.Outlined.PlayArrow,
                            onClick = viewModel::createAndContinueToBriefing,
                            enabled = uiState.canCreate,
                            testTag = "custom_mock_continue_button",
                        )
                    }
                }
            }
        }
    }
}
