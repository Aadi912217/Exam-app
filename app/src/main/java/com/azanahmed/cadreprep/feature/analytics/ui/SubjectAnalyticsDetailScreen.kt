package com.azanahmed.cadreprep.feature.analytics.ui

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
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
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
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.feature.analytics.domain.TopicAnalytics
import com.azanahmed.cadreprep.feature.analytics.presentation.SubjectAnalyticsViewModel
import kotlin.math.roundToInt

@Composable
fun SubjectAnalyticsDetailScreen(
    viewModel: SubjectAnalyticsViewModel,
    onNavigateBack: () -> Unit,
    onPracticeSubject: (String) -> Unit,
    onPracticeTopic: (subjectId: String, topicId: String) -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onOpenAiStudyNotes: (subjectId: String, topicId: String) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val detail = uiState.detail

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("subject_analytics_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = detail?.subject?.subjectName ?: "Subject Analytics",
                subtitle = "Topic-by-topic accuracy & speed",
                onNavigateBack = onNavigateBack,
            )
        },
        bottomBar = {
            if (detail != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                    ) {
                        PrimaryActionButton(
                            text = "Practice ${detail.subject.subjectName}",
                            leadingIcon = Icons.Outlined.PlayArrow,
                            onClick = { onPracticeSubject(detail.subject.subjectId) },
                            testTag = "subject_analytics_practice_button",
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
            when {
                uiState.isLoading -> LoadingStateView(message = "Loading subject analytics...")
                detail == null -> EmptyStateView(
                    title = "Subject Not Found",
                    message = "This subject is not currently available.",
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                )
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 800.dp),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        item {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AnalyticsTimeRange.entries) { range ->
                                    SelectionChip(
                                        label = range.label,
                                        selected = uiState.timeRange == range,
                                        onClick = { viewModel.selectTimeRange(range) },
                                        testTag = "subject_analytics_range_${range.name}",
                                    )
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
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = if (detail.subject.totalEvents == 0) {
                                            "No attempts in ${uiState.timeRange.label}"
                                        } else {
                                            "${detail.subject.accuracyPercent.roundToInt()}% Accuracy • ${detail.subject.totalEvents} Answers"
                                        },
                                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${detail.subject.distinctQuestions} distinct questions • Avg ${formatShortDurationSeconds(detail.subject.avgAnsweringDurationMs)}/Q",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Topics (${detail.topics.size})",
                                subtitle = "Weak topics are flagged using 90-day qualified accuracy",
                            )
                        }

                        items(
                            items = detail.topics,
                            key = { it.topicId },
                        ) { topic ->
                            TopicAnalyticsCard(
                                topic = topic,
                                isWeak = topic.topicId in detail.weakTopicIds,
                                aiTutorEnabled = aiTutorEnabled,
                                onPracticeTopic = {
                                    onPracticeTopic(topic.subjectId, topic.topicId)
                                },
                                onOpenAiNotes = {
                                    onOpenAiStudyNotes(topic.subjectId, topic.topicId)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicAnalyticsCard(
    topic: TopicAnalytics,
    isWeak: Boolean,
    aiTutorEnabled: Boolean,
    onPracticeTopic: () -> Unit,
    onOpenAiNotes: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("subject_analytics_topic_${topic.topicId}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (isWeak) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        ),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.topicName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (isWeak) {
                        Text(
                            text = "Weak Topic (<60% qualified)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                Text(
                    text = if (topic.totalEvents == 0) "—" else "${topic.accuracyPercent.roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (isWeak) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                )
            }

            if (topic.totalEvents > 0) {
                LinearProgressIndicator(
                    progress = { (topic.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "${topic.totalEvents} answers • ${topic.distinctQuestions} questions • Avg ${formatShortDurationSeconds(topic.avgAnsweringDurationMs)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    text = "Not attempted in this time range",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            OutlinedButton(
                onClick = onPracticeTopic,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("subject_analytics_practice_topic_${topic.topicId}"),
            ) {
                Text("Practice Topic")
            }

            if (aiTutorEnabled) {
                OutlinedButton(
                    onClick = onOpenAiNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("subject_analytics_ai_notes_${topic.topicId}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text("AI Study Notes")
                }
            }
        }
    }
}
