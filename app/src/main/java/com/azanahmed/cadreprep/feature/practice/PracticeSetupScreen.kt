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
import androidx.compose.foundation.lazy.LazyRow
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
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.AttemptFilter
import com.azanahmed.cadreprep.core.model.DifficultyFilter
import com.azanahmed.cadreprep.core.model.FeedbackMode
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.PracticeSetupConfig

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeSetupScreen(
    viewModel: PracticeSetupViewModel,
    onNavigateBack: () -> Unit,
    onSessionStarted: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val config = uiState.config

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("practice_setup_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Configure Practice",
                subtitle = config.mode.title,
                onNavigateBack = onNavigateBack,
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (uiState.errorMessage != null) {
                        Text(
                            text = uiState.errorMessage!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                    PrimaryActionButton(
                        text = when {
                            uiState.isStarting -> "Creating Session..."
                            uiState.matchingQuestionCount == 0 -> "No Matching Questions Available"
                            uiState.matchingQuestionCount < config.targetQuestionCount ->
                                "Start Practice (${uiState.effectiveQuestionCount} Available)"
                            else -> "Start Practice (${uiState.effectiveQuestionCount} Questions)"
                        },
                        leadingIcon = Icons.Outlined.PlayArrow,
                        enabled = uiState.canStart,
                        onClick = { viewModel.startPractice(onSessionStarted) },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "start_practice_button",
                    )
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
                LoadingStateView(message = "Loading practice configuration...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp)
                        .testTag("practice_setup_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (uiState.isDebugContentAllowed) {
                        item {
                            DisclaimerBanner(
                                title = "Development Content Notice",
                                text = "Development sample content — pending independent editorial review.",
                                testTag = "setup_debug_sample_banner",
                            )
                        }
                    }

                    // Mode Switcher
                    item {
                        SectionHeader(title = "Practice Mode")
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(PracticeMode.STANDARD_SETUP_MODES) { mode ->
                                SelectionChip(
                                    label = mode.title,
                                    selected = config.mode == mode,
                                    onClick = { viewModel.selectMode(mode) },
                                    testTag = "setup_mode_${mode.name}",
                                )
                            }
                        }
                    }

                    // Exam-specific selector & mandatory non-official-syllabus notice
                    if (config.mode == PracticeMode.EXAM || config.mode == PracticeMode.RANDOM) {
                        item {
                            SectionHeader(
                                title = if (config.mode == PracticeMode.EXAM) {
                                    "Select Exam Profile"
                                } else {
                                    "Optional Exam Filter"
                                },
                                subtitle = "Filter by general preparation relevance mappings",
                            )
                        }
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (config.mode == PracticeMode.RANDOM) {
                                    SelectionChip(
                                        label = "All Exams",
                                        selected = config.selectedExamProfileId == null,
                                        onClick = { viewModel.selectExamProfile(null) },
                                        testTag = "setup_exam_all",
                                    )
                                }
                                uiState.examProfiles.forEach { exam ->
                                    SelectionChip(
                                        label = exam.title,
                                        selected = config.selectedExamProfileId == exam.id,
                                        onClick = { viewModel.selectExamProfile(exam.id) },
                                        testTag = "setup_exam_${exam.id}",
                                    )
                                }
                            }
                        }
                        if (config.mode == PracticeMode.EXAM) {
                            item {
                                DisclaimerBanner(
                                    title = "General Preparation Mapping Notice",
                                    text = "Questions in Exam-Specific Prep use general preparation relevance mappings. They do NOT constitute an official syllabus or verified examination pattern.",
                                    testTag = "practice_setup_exam_notice",
                                )
                            }
                        }
                    }

                    // Subject Selection
                    item {
                        SectionHeader(
                            title = when (config.mode) {
                                PracticeMode.SUBJECT, PracticeMode.TOPIC -> "Select Subject"
                                PracticeMode.RANDOM,
                                PracticeMode.DIFFICULTY,
                                PracticeMode.EXAM,
                                PracticeMode.MISTAKES_REVISION,
                                PracticeMode.BOOKMARK_REVISION,
                                PracticeMode.DAILY_CHALLENGE,
                                -> "Filter Subjects (Optional)"
                            },
                            subtitle = if (config.mode == PracticeMode.RANDOM || config.mode == PracticeMode.DIFFICULTY || config.mode == PracticeMode.EXAM) {
                                "Leave unselected to include all subjects"
                            } else {
                                null
                            },
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (config.mode == PracticeMode.RANDOM || config.mode == PracticeMode.DIFFICULTY || config.mode == PracticeMode.EXAM) {
                                SelectionChip(
                                    label = "All Subjects",
                                    selected = config.selectedSubjectIds.isEmpty(),
                                    onClick = viewModel::clearSelectedSubjects,
                                    testTag = "setup_subject_ALL",
                                )
                            }
                            uiState.subjects.forEach { subject ->
                                val isSingleSelect = config.mode == PracticeMode.SUBJECT || config.mode == PracticeMode.TOPIC
                                val selected = subject.id in config.selectedSubjectIds
                                SelectionChip(
                                    label = subject.name,
                                    selected = selected,
                                    onClick = {
                                        if (isSingleSelect) {
                                            viewModel.selectSingleSubject(subject.id)
                                        } else {
                                            viewModel.toggleMultiSubject(subject.id)
                                        }
                                    },
                                    testTag = "setup_subject_${subject.id}",
                                )
                            }
                        }
                    }

                    // Topic Selection for SUBJECT (optional) and TOPIC (required)
                    if ((config.mode == PracticeMode.SUBJECT || config.mode == PracticeMode.TOPIC) &&
                        uiState.availableTopics.isNotEmpty()
                    ) {
                        item {
                            SectionHeader(
                                title = if (config.mode == PracticeMode.TOPIC) "Select Topic" else "Topic Filter (Optional)",
                            )
                        }
                        item {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (config.mode == PracticeMode.SUBJECT) {
                                    SelectionChip(
                                        label = "All Topics",
                                        selected = config.selectedTopicId == null,
                                        onClick = { viewModel.selectTopic(null) },
                                        testTag = "setup_topic_ALL",
                                    )
                                }
                                uiState.availableTopics.forEach { topic ->
                                    SelectionChip(
                                        label = topic.name,
                                        selected = config.selectedTopicId == topic.id,
                                        onClick = { viewModel.selectTopic(topic.id) },
                                        testTag = "setup_topic_${topic.id}",
                                    )
                                }
                            }
                        }
                    }

                    // Difficulty Filter
                    item {
                        SectionHeader(title = "Difficulty")
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DifficultyFilter.entries.forEach { difficulty ->
                                SelectionChip(
                                    label = difficulty.label,
                                    selected = config.difficultyFilter == difficulty,
                                    onClick = { viewModel.selectDifficulty(difficulty) },
                                    testTag = "setup_difficulty_${difficulty.name}",
                                )
                            }
                        }
                    }

                    // Attempt Filter
                    item {
                        SectionHeader(title = "Question History Filter")
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AttemptFilter.entries.forEach { filter ->
                                SelectionChip(
                                    label = filter.label,
                                    selected = config.attemptFilter == filter,
                                    onClick = { viewModel.selectAttemptFilter(filter) },
                                    testTag = "setup_attempt_${filter.name}",
                                )
                            }
                        }
                    }

                    // Feedback Mode
                    item {
                        SectionHeader(
                            title = "Feedback Mode",
                            subtitle = "Immediate shows explanations right away; Check at End tests recall first",
                        )
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FeedbackMode.entries.forEach { feedback ->
                                SelectionChip(
                                    label = feedback.label,
                                    selected = config.feedbackMode == feedback,
                                    onClick = { viewModel.selectFeedbackMode(feedback) },
                                    testTag = "setup_feedback_${feedback.name}",
                                )
                            }
                        }
                    }

                    // Question Count
                    item {
                        SectionHeader(title = "Question Count")
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PracticeSetupConfig.QUESTION_COUNT_OPTIONS.forEach { count ->
                                SelectionChip(
                                    label = "$count MCQs",
                                    selected = config.targetQuestionCount == count,
                                    onClick = { viewModel.selectQuestionCount(count) },
                                    testTag = "setup_count_$count",
                                )
                            }
                        }
                    }

                    // Configuration Summary Card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_summary_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "Session Summary",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Matching questions available: ${uiState.matchingQuestionCount}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (uiState.matchingQuestionCount > 0) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.error
                                    },
                                )
                                if (uiState.matchingQuestionCount in 1 until config.targetQuestionCount) {
                                    Text(
                                        text = "Fewer than ${config.targetQuestionCount} matching questions are available. Your session will include all ${uiState.matchingQuestionCount} without duplicates.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                } else if (uiState.matchingQuestionCount == 0) {
                                    Text(
                                        text = if (uiState.isDebugContentAllowed) {
                                            "No questions match the selected filters. Try broadening difficulty, topic, or attempt history."
                                        } else {
                                            "No verified published questions are available in this build for the selected filters."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "Practice sessions have no negative marking and pause cleanly if you leave.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
