package com.azanahmed.cadreprep.feature.revision.ui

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.MistakeFilterStatus
import com.azanahmed.cadreprep.core.model.MistakeSortOrder
import com.azanahmed.cadreprep.feature.revision.domain.MistakeQuestionItem
import com.azanahmed.cadreprep.feature.revision.presentation.MistakesHubViewModel

@Composable
fun MistakesHubScreen(
    viewModel: MistakesHubViewModel,
    onNavigateBack: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onSessionStarted: (String) -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onAskAiTutor: (questionId: String) -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mistakes_hub_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Mistakes & Revision",
                subtitle = "2 consecutive correct answers in revision mark mastered",
                onNavigateBack = onNavigateBack,
            )
        },
        bottomBar = {
            if (uiState.retryCandidateCount > 0) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        uiState.errorMessage?.let { error ->
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        PrimaryActionButton(
                            text = if (uiState.isStartingRevision) {
                                "Preparing Revision..."
                            } else {
                                "Retry Mistakes (${uiState.retryCandidateCount})"
                            },
                            leadingIcon = Icons.Outlined.Replay,
                            enabled = !uiState.isStartingRevision,
                            onClick = { viewModel.startRetryMistakes(onSessionStarted) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "mistakes_retry_button",
                        )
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
                LoadingStateView(message = "Loading revision queue...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp)
                        .testTag("mistakes_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        MistakesSummaryCard(
                            activeMistakes = uiState.summary.activeMistakesCount,
                            masteredCount = uiState.summary.masteredCount,
                            bookmarkCount = uiState.summary.bookmarkCount,
                            onOpenBookmarks = onOpenBookmarks,
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Revision Status",
                            subtitle = "Bookmarks stay saved independently from mistake mastery",
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MistakeFilterStatus.entries) { status ->
                                SelectionChip(
                                    label = status.label,
                                    selected = uiState.filterState.status == status,
                                    onClick = { viewModel.selectStatus(status) },
                                    testTag = "mistakes_status_${status.name}",
                                )
                            }
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(MistakeSortOrder.entries) { sortOrder ->
                                SelectionChip(
                                    label = sortOrder.label,
                                    selected = uiState.filterState.sortOrder == sortOrder,
                                    onClick = { viewModel.selectSortOrder(sortOrder) },
                                    testTag = "mistakes_sort_${sortOrder.name}",
                                )
                            }
                        }
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                SelectionChip(
                                    label = "All Subjects",
                                    selected = uiState.filterState.subjectId == null,
                                    onClick = { viewModel.selectSubject(null) },
                                    testTag = "mistakes_subject_ALL",
                                )
                            }
                            items(uiState.subjects, key = { it.id }) { subject ->
                                SelectionChip(
                                    label = subject.name,
                                    selected = uiState.filterState.subjectId == subject.id,
                                    onClick = { viewModel.selectSubject(subject.id) },
                                    testTag = "mistakes_subject_${subject.id}",
                                )
                            }
                        }
                    }

                    if (uiState.availableTopics.isNotEmpty()) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    SelectionChip(
                                        label = "All Topics",
                                        selected = uiState.filterState.topicId == null,
                                        onClick = { viewModel.selectTopic(null) },
                                        testTag = "mistakes_topic_ALL",
                                    )
                                }
                                items(uiState.availableTopics, key = { it.id }) { topic ->
                                    SelectionChip(
                                        label = topic.name,
                                        selected = uiState.filterState.topicId == topic.id,
                                        onClick = { viewModel.selectTopic(topic.id) },
                                        testTag = "mistakes_topic_${topic.id}",
                                    )
                                }
                            }
                        }
                    }

                    if (uiState.filteredItems.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = if (uiState.summary.allMissedCount == 0) {
                                    "No Mistakes Recorded Yet"
                                } else {
                                    "No Questions Match These Filters"
                                },
                                message = if (uiState.summary.allMissedCount == 0) {
                                    "Any wrong answer in Practice, Daily Challenge, or submitted Mock Exams is automatically tracked here for revision."
                                } else {
                                    "Adjust your status, subject, or topic filter to view other missed or mastered questions."
                                },
                                icon = Icons.Outlined.CheckCircle,
                                testTag = "mistakes_empty_state",
                            )
                        }
                    } else {
                        items(
                            items = uiState.filteredItems,
                            key = { it.questionId },
                        ) { item ->
                            MistakeItemCard(
                                item = item,
                                aiTutorEnabled = aiTutorEnabled,
                                onToggleBookmark = { viewModel.toggleBookmark(item.questionId) },
                                onPracticeItem = {
                                    viewModel.startSingleQuestionRevision(item, onSessionStarted)
                                },
                                onAskAi = { onAskAiTutor(item.questionId) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MistakesSummaryCard(
    activeMistakes: Int,
    masteredCount: Int,
    bookmarkCount: Int,
    onOpenBookmarks: () -> Unit,
) {
    val semantic = CadrePrepThemeTokens.semanticColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mistakes_summary_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SummaryStatTile(
                    label = "Needs Revision",
                    value = activeMistakes.toString(),
                    accentColor = if (activeMistakes > 0) MaterialTheme.colorScheme.error else semantic.success,
                    modifier = Modifier.weight(1f),
                    testTag = "mistakes_active_count",
                )
                SummaryStatTile(
                    label = "Mastered",
                    value = masteredCount.toString(),
                    accentColor = semantic.success,
                    modifier = Modifier.weight(1f),
                    testTag = "mistakes_mastered_count",
                )
                SummaryStatTile(
                    label = "Bookmarks",
                    value = bookmarkCount.toString(),
                    accentColor = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                    testTag = "mistakes_bookmark_count",
                )
            }
            OutlinedButton(
                onClick = onOpenBookmarks,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("mistakes_open_bookmarks_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.BookmarkBorder,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text("Open Bookmarked Questions ($bookmarkCount)")
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    label: String,
    value: String,
    accentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Surface(
        modifier = modifier.testTag(testTag),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = accentColor,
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
private fun MistakeItemCard(
    item: MistakeQuestionItem,
    aiTutorEnabled: Boolean,
    onToggleBookmark: () -> Unit,
    onPracticeItem: () -> Unit,
    onAskAi: () -> Unit,
) {
    val semantic = CadrePrepThemeTokens.semanticColors
    val badgeBg = if (item.needsRevision) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        semantic.successContainer
    }
    val badgeText = if (item.needsRevision) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        semantic.success
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("mistake_card_${item.questionId}"),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.subjectName} • ${item.topicName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary,
                    )
                    Text(
                        text = item.difficulty.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = badgeBg,
                ) {
                    Text(
                        text = if (item.needsRevision) {
                            "Streak ${item.consecutiveCorrectRevision}/${item.masteryStreakTarget}"
                        } else {
                            "Mastered"
                        },
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = badgeText,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .testTag("mistake_status_badge_${item.questionId}"),
                    )
                }
                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("mistake_bookmark_${item.questionId}"),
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
                    )
                }
            }

            Text(
                text = item.statement,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Missed ${item.incorrectCount}x • ${item.totalAttempts} attempts • ${item.correctCount} correct",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = onPracticeItem,
                    modifier = Modifier.testTag("mistake_practice_single_${item.questionId}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 4.dp),
                    )
                    Text("Revise")
                }
            }
            if (aiTutorEnabled) {
                OutlinedButton(
                    onClick = onAskAi,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("mistake_ask_ai_${item.questionId}"),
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
