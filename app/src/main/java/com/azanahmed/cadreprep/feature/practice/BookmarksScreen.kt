package com.azanahmed.cadreprep.feature.practice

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
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkRemove
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.BookmarkEntry

@Composable
fun BookmarksScreen(
    viewModel: BookmarksViewModel,
    onNavigateBack: () -> Unit,
    onSessionStarted: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("bookmarks_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Bookmarked Questions",
                subtitle = "${uiState.totalBookmarkCount} saved offline",
                onNavigateBack = onNavigateBack,
            )
        },
        bottomBar = {
            if (uiState.totalBookmarkCount > 0) {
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
                        uiState.errorMessage?.let { err ->
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                        val actionCount = if (uiState.selectedSubjectId == null) {
                            uiState.totalBookmarkCount
                        } else {
                            uiState.bookmarks.size
                        }
                        PrimaryActionButton(
                            text = when {
                                uiState.isStartingPractice -> "Preparing Session..."
                                uiState.selectedSubjectId != null -> "Practice Filtered Bookmarks ($actionCount)"
                                else -> "Practice Bookmarked Questions ($actionCount)"
                            },
                            leadingIcon = Icons.Outlined.PlayArrow,
                            enabled = !uiState.isStartingPractice && actionCount > 0,
                            onClick = { viewModel.startBookmarkedPractice(onSessionStarted) },
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "practice_bookmarked_button",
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
                LoadingStateView(message = "Loading bookmarks...")
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp),
                ) {
                    OutlinedTextField(
                        value = uiState.searchQuery,
                        onValueChange = viewModel::onSearchQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("bookmarks_search_input"),
                        singleLine = true,
                        placeholder = { Text("Search saved questions or explanations...") },
                        leadingIcon = {
                            Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (uiState.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.onSearchQueryChange("") }) {
                                    Icon(
                                        imageVector = Icons.Outlined.Clear,
                                        contentDescription = "Clear bookmark search",
                                    )
                                }
                            }
                        },
                        shape = MaterialTheme.shapes.medium,
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        item {
                            SelectionChip(
                                label = "All Subjects",
                                selected = uiState.selectedSubjectId == null,
                                onClick = { viewModel.selectSubjectFilter(null) },
                                testTag = "bookmarks_subject_ALL",
                            )
                        }
                        items(uiState.subjects, key = { it.id }) { subject ->
                            SelectionChip(
                                label = subject.name,
                                selected = uiState.selectedSubjectId == subject.id,
                                onClick = { viewModel.selectSubjectFilter(subject.id) },
                                testTag = "bookmarks_subject_${subject.id}",
                            )
                        }
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("bookmarks_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        if (uiState.bookmarks.isEmpty()) {
                            item {
                                EmptyStateView(
                                    title = if (uiState.totalBookmarkCount == 0) {
                                        "No Bookmarked Questions Yet"
                                    } else {
                                        "No Matching Bookmarks"
                                    },
                                    message = if (uiState.totalBookmarkCount == 0) {
                                        "Tap the bookmark icon during practice or result review to save questions here."
                                    } else {
                                        "Try clearing your search query or subject filter."
                                    },
                                    icon = Icons.Outlined.BookmarkAdded,
                                    testTag = "bookmarks_empty_state",
                                )
                            }
                        } else {
                            items(
                                items = uiState.bookmarks,
                                key = { it.questionId },
                            ) { entry ->
                                BookmarkItemCard(
                                    entry = entry,
                                    expanded = entry.questionId in uiState.expandedQuestionIds,
                                    onToggleExpand = { viewModel.toggleExplanation(entry.questionId) },
                                    onRemove = { viewModel.removeBookmark(entry.questionId) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookmarkItemCard(
    entry: BookmarkEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onRemove: () -> Unit,
) {
    val question = entry.question
    val correctOption = question.options.firstOrNull { it.optionId == question.correctOptionId }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bookmark_card_${question.questionId}"),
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
                    text = "${question.subjectName.ifEmpty { question.subjectId }} • ${question.topicName.ifEmpty { question.topicId }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onRemove,
                    modifier = Modifier.testTag("bookmark_remove_${question.questionId}"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BookmarkRemove,
                        contentDescription = "Remove bookmark",
                    )
                }
            }

            Text(
                text = question.statement,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            TextButton(
                onClick = onToggleExpand,
                modifier = Modifier.testTag("bookmark_toggle_explanation_${question.questionId}"),
            ) {
                Text(if (expanded) "Hide Answer & Explanation" else "View Answer & Explanation")
            }

            if (expanded) {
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
            }
        }
    }
}
