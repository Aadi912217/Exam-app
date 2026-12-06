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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Today
import androidx.compose.material.icons.outlined.Topic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PracticeHubScreen(
    viewModel: PracticeHubViewModel,
    onOpenSetup: (mode: PracticeMode, subjectId: String?, topicId: String?) -> Unit,
    onResumeSession: (String) -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenMistakes: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("practice_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Practice Engine",
                subtitle = "Offline MCQ drills with answer explanations",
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
                LoadingStateView(message = "Loading question bank...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp)
                        .testTag("practice_hub_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (uiState.isDebugContentAllowed && uiState.availableQuestionCount > 0) {
                        item {
                            DisclaimerBanner(
                                title = "Development Sample Question Bank (${uiState.availableQuestionCount} MCQs)",
                                text = "Development sample content — pending independent editorial review.",
                                testTag = "practice_debug_sample_banner",
                            )
                        }
                    } else if (!uiState.isDebugContentAllowed && uiState.availableQuestionCount == 0) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("practice_release_empty_banner"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.Top,
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Info,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = "Verified Production Questions Pending",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "No editorial-verified published question packs are currently installed in this release build. Browse subjects and topics below while approved question packs are prepared.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    uiState.inProgressSession?.let { activeSession ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("practice_hub_resume_card"),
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
                                        text = "Session In Progress",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = activeSession.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = "Question ${activeSession.currentQuestionIndex + 1} of ${activeSession.totalQuestions} • ${activeSession.answeredCount} answered • ${formatDurationMs(activeSession.accumulatedTimeMs)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    PrimaryActionButton(
                                        text = "Resume Practice",
                                        leadingIcon = Icons.Outlined.PlayArrow,
                                        onClick = { onResumeSession(activeSession.sessionId) },
                                        testTag = "practice_hub_resume_button",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SecondaryActionButton(
                                text = "Bookmarks (${uiState.bookmarkCount})",
                                leadingIcon = Icons.Outlined.BookmarkBorder,
                                onClick = onOpenBookmarks,
                                modifier = Modifier.weight(1f),
                                testTag = "practice_hub_bookmarks_button",
                            )
                            SecondaryActionButton(
                                text = "History (${uiState.completedSessionCount})",
                                leadingIcon = Icons.Outlined.History,
                                onClick = onOpenHistory,
                                modifier = Modifier.weight(1f),
                                testTag = "practice_hub_history_button",
                            )
                        }
                    }

                    item {
                        SecondaryActionButton(
                            text = "Mistakes & Revision Queue",
                            leadingIcon = Icons.Outlined.Replay,
                            onClick = onOpenMistakes,
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "practice_hub_mistakes_button",
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Practice Modes",
                            subtitle = "Choose how you want to drill offline MCQs",
                        )
                    }

                    items(PracticeMode.STANDARD_SETUP_MODES, key = { it.name }) { mode ->
                        PracticeModeCard(
                            mode = mode,
                            onClick = { onOpenSetup(mode, null, null) },
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Browse Subjects & Topics",
                            subtitle = "${uiState.subjects.size} core subjects across Pakistan competitive exams",
                        )
                    }

                    items(uiState.subjects, key = { it.id }) { subject ->
                        SubjectBrowseCard(
                            subject = subject,
                            topics = uiState.topicsBySubject[subject.id].orEmpty(),
                            onPracticeSubject = { onOpenSetup(PracticeMode.SUBJECT, subject.id, null) },
                            onPracticeTopic = { topicId ->
                                onOpenSetup(PracticeMode.TOPIC, subject.id, topicId)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PracticeModeCard(
    mode: PracticeMode,
    onClick: () -> Unit,
) {
    val icon: ImageVector = when (mode) {
        PracticeMode.SUBJECT -> Icons.AutoMirrored.Outlined.MenuBook
        PracticeMode.TOPIC -> Icons.Outlined.Topic
        PracticeMode.RANDOM -> Icons.Outlined.Shuffle
        PracticeMode.DIFFICULTY -> Icons.Outlined.Tune
        PracticeMode.EXAM -> Icons.Outlined.School
        PracticeMode.MISTAKES_REVISION -> Icons.Outlined.Replay
        PracticeMode.BOOKMARK_REVISION -> Icons.Outlined.BookmarkBorder
        PracticeMode.DAILY_CHALLENGE -> Icons.Outlined.Today
    }

    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("practice_mode_card_${mode.name}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .padding(10.dp)
                        .size(22.dp),
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = mode.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubjectBrowseCard(
    subject: Subject,
    topics: List<Topic>,
    onPracticeSubject: () -> Unit,
    onPracticeTopic: (String) -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("practice_subject_card_${subject.id}"),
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
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = subject.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = subject.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (topics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    topics.forEach { topic ->
                        Surface(
                            onClick = { onPracticeTopic(topic.id) },
                            modifier = Modifier.testTag("practice_topic_chip_${topic.id}"),
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = topic.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }

            SecondaryActionButton(
                text = "Configure Subject Practice",
                leadingIcon = Icons.Outlined.Quiz,
                onClick = onPracticeSubject,
                modifier = Modifier.fillMaxWidth(),
                testTag = "practice_subject_button_${subject.id}",
            )
        }
    }
}
