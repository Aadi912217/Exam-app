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
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.WarningAmber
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
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.Phase4Constants
import com.azanahmed.cadreprep.feature.analytics.domain.SourceComparisonItem
import com.azanahmed.cadreprep.feature.analytics.domain.SubjectAnalytics
import com.azanahmed.cadreprep.feature.analytics.domain.WeakTopicItem
import com.azanahmed.cadreprep.feature.analytics.presentation.AnalyticsOverviewViewModel
import com.azanahmed.cadreprep.feature.practice.formatDurationMs
import kotlin.math.roundToInt

@Composable
fun AnalyticsOverviewScreen(
    viewModel: AnalyticsOverviewViewModel,
    onOpenMistakesHub: () -> Unit,
    onOpenSubjectAnalytics: (String) -> Unit,
    onStartPracticeSession: (String) -> Unit,
    onOpenPracticeHub: () -> Unit,
    modifier: Modifier = Modifier,
    aiTutorEnabled: Boolean = true,
    onOpenAiStudyPlan: () -> Unit = {},
    onOpenAiStudyNotes: (subjectId: String, topicId: String) -> Unit = { _, _ -> },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val overview = uiState.overview

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("analytics_overview_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Progress & Analytics",
                subtitle = "Accuracy, speed, study time & weak topics",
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
                LoadingStateView(message = "Calculating analytics...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp)
                        .testTag("analytics_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AnalyticsTimeRange.entries) { range ->
                                SelectionChip(
                                    label = range.label,
                                    selected = uiState.timeRange == range,
                                    onClick = { viewModel.selectTimeRange(range) },
                                    testTag = "analytics_range_${range.name}",
                                )
                            }
                        }
                    }

                    if (uiState.actionError != null) {
                        item {
                            Text(
                                text = uiState.actionError!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    item {
                        KpiOverviewGrid(
                            answered = overview.totalAnsweredEvents,
                            accuracyPercent = overview.accuracyPercent,
                            avgDurationMs = overview.avgAnsweringDurationMs,
                            studyTimeMs = overview.totalStudyTimeMs,
                        )
                    }

                    item {
                        MistakesQuickCard(
                            activeMistakes = overview.activeMistakesCount,
                            masteredCount = overview.masteredMistakesCount,
                            onOpenMistakesHub = onOpenMistakesHub,
                        )
                    }

                    if (aiTutorEnabled) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("analytics_ai_study_plan_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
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
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(
                                            text = "AI Study Plan",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = "Generate a personalized 3–7 day schedule from your weak topics and mistakes queue.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = onOpenAiStudyPlan,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("analytics_ai_study_plan_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.AutoAwesome,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text("Open AI Study Plan")
                                    }
                                }
                            }
                        }
                    }

                    if (!overview.hasAnyActivity) {
                        item {
                            EmptyStateView(
                                title = "No Study Activity Yet",
                                message = if (uiState.isDebugContentAllowed) {
                                    "Answer MCQs in Practice, complete today's Daily Challenge, or submit a Mock Exam to unlock real accuracy trends and weak-topic detection."
                                } else {
                                    "No verified published question attempts recorded in this period yet."
                                },
                                icon = Icons.Outlined.Analytics,
                                actionLabel = "Go to Practice",
                                onActionClick = onOpenPracticeHub,
                                testTag = "analytics_empty_state",
                            )
                        }
                    } else {
                        item {
                            DailyActivityBarChart(points = overview.dailyPoints)
                        }

                        item {
                            AccuracyTrendLineChart(points = overview.dailyPoints)
                        }

                        item {
                            SectionHeader(
                                title = "Weak-Topic Detection",
                                subtitle = "Evaluated over last ${Phase4Constants.WEAK_TOPIC_WINDOW_DAYS} PKT days",
                            )
                        }

                        if (overview.weakTopics.isEmpty()) {
                            item {
                                WeakTopicEmptyOrInsufficientCard(
                                    insufficientCount = overview.insufficientEvidenceTopicCount,
                                )
                            }
                        } else {
                            items(
                                items = overview.weakTopics,
                                key = { it.topicId },
                            ) { weakTopic ->
                                WeakTopicCard(
                                    item = weakTopic,
                                    enabled = !uiState.isStartingRevision,
                                    aiTutorEnabled = aiTutorEnabled,
                                    onRevise = {
                                        viewModel.startWeakTopicRevision(
                                            weakTopic = weakTopic,
                                            onSessionStarted = onStartPracticeSession,
                                        )
                                    },
                                    onOpenAiNotes = {
                                        onOpenAiStudyNotes(weakTopic.subjectId, weakTopic.topicId)
                                    },
                                )
                            }
                        }

                        item {
                            SectionHeader(
                                title = "Mode Comparison",
                                subtitle = "Accuracy & speed by study mode",
                            )
                        }

                        item {
                            SourceComparisonCard(items = overview.sourceComparisons)
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Subject Breakdown",
                            subtitle = "Tap any subject for topic-level performance",
                        )
                    }

                    items(
                        items = overview.subjectStats,
                        key = { it.subjectId },
                    ) { subject ->
                        SubjectAnalyticsCard(
                            subject = subject,
                            onClick = { onOpenSubjectAnalytics(subject.subjectId) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KpiOverviewGrid(
    answered: Int,
    accuracyPercent: Double,
    avgDurationMs: Long,
    studyTimeMs: Long,
) {
    val semantic = CadrePrepThemeTokens.semanticColors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTileCard(
                label = "Questions Answered",
                value = answered.toString(),
                accent = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                testTag = "analytics_kpi_answered",
            )
            MetricTileCard(
                label = "Accuracy",
                value = if (answered == 0) "—" else "${accuracyPercent.roundToInt()}%",
                accent = if (answered > 0 && accuracyPercent >= 60.0) semantic.success else MaterialTheme.colorScheme.secondary,
                modifier = Modifier.weight(1f),
                testTag = "analytics_kpi_accuracy",
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MetricTileCard(
                label = "Avg Speed / Q",
                value = if (answered == 0) "—" else formatShortDurationSeconds(avgDurationMs),
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                testTag = "analytics_kpi_speed",
            )
            MetricTileCard(
                label = "Study Time",
                value = formatDurationMs(studyTimeMs),
                accent = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                testTag = "analytics_kpi_study_time",
            )
        }
    }
}

@Composable
private fun MetricTileCard(
    label: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    testTag: String,
) {
    Card(
        modifier = modifier.testTag(testTag),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                color = accent,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MistakesQuickCard(
    activeMistakes: Int,
    masteredCount: Int,
    onOpenMistakesHub: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_mistakes_card"),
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
                        text = "Mistakes & Revision Queue",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$activeMistakes needing revision • $masteredCount mastered (2/2)",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            OutlinedButton(
                onClick = onOpenMistakesHub,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("analytics_open_mistakes_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Replay,
                    contentDescription = null,
                    modifier = Modifier.padding(end = 8.dp),
                )
                Text("Open Mistakes & Revision")
            }
        }
    }
}

@Composable
private fun WeakTopicEmptyOrInsufficientCard(
    insufficientCount: Int,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_weak_topics_insufficient_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                    text = "No Qualified Weak Topics Yet",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (insufficientCount > 0) {
                        "$insufficientCount topic(s) have partial data, but weak-topic classification requires at least ${Phase4Constants.WEAK_TOPIC_MIN_DISTINCT_QUESTIONS} distinct questions and ${Phase4Constants.WEAK_TOPIC_MIN_EVENTS} answers (< ${Phase4Constants.WEAK_TOPIC_ACCURACY_THRESHOLD_PERCENT.toInt()}% accuracy) in the last ${Phase4Constants.WEAK_TOPIC_WINDOW_DAYS} days."
                    } else {
                        "All topics meeting the minimum sample size (${Phase4Constants.WEAK_TOPIC_MIN_DISTINCT_QUESTIONS} distinct questions, ${Phase4Constants.WEAK_TOPIC_MIN_EVENTS} answers) are currently at or above ${Phase4Constants.WEAK_TOPIC_ACCURACY_THRESHOLD_PERCENT.toInt()}% accuracy."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun WeakTopicCard(
    item: WeakTopicItem,
    enabled: Boolean,
    aiTutorEnabled: Boolean,
    onRevise: () -> Unit,
    onOpenAiNotes: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_weak_topic_card_${item.topicId}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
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
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Column {
                        Text(
                            text = item.topicName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = item.subjectName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Text(
                        text = "${item.accuracyPercent.roundToInt()}%",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            Text(
                text = "${item.totalEvents} answers across ${item.distinctQuestions} questions • ${item.wrongCount} missed",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PrimaryActionButton(
                text = if (item.activeMistakeCount > 0) {
                    "Revise Weak Topic (${item.activeMistakeCount} due)"
                } else {
                    "Practice Weak Topic"
                },
                leadingIcon = Icons.Outlined.PlayArrow,
                enabled = enabled,
                onClick = onRevise,
                testTag = "analytics_revise_weak_topic_${item.topicId}",
            )

            if (aiTutorEnabled) {
                OutlinedButton(
                    onClick = onOpenAiNotes,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("analytics_ai_notes_${item.topicId}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.padding(end = 6.dp),
                    )
                    Text("Generate AI Study Notes")
                }
            }
        }
    }
}

@Composable
private fun SourceComparisonCard(items: List<SourceComparisonItem>) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_source_comparison_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.sourceType.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (item.totalEvents == 0) {
                                "No attempts in this period"
                            } else {
                                "${item.totalEvents} answered • ${formatShortDurationSeconds(item.avgAnsweringDurationMs)}/Q"
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = if (item.totalEvents == 0) "—" else "${item.accuracyPercent.roundToInt()}%",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SubjectAnalyticsCard(
    subject: SubjectAnalytics,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analytics_subject_card_${subject.subjectId}"),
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
                    text = subject.subjectName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (subject.totalEvents == 0) "—" else "${subject.accuracyPercent.roundToInt()}%",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = Icons.Outlined.ChevronRight,
                    contentDescription = "Open ${subject.subjectName} analytics",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (subject.totalEvents > 0) {
                LinearProgressIndicator(
                    progress = { (subject.accuracyPercent / 100.0).toFloat().coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "${subject.totalEvents} answers • ${subject.distinctQuestions} questions • Avg ${formatShortDurationSeconds(subject.avgAnsweringDurationMs)}",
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
        }
    }
}

internal fun formatShortDurationSeconds(durationMs: Long): String {
    if (durationMs <= 0L) return "0s"
    val tenths = (durationMs / 100.0).roundToInt()
    val whole = tenths / 10
    val rem = tenths % 10
    return if (whole >= 60) {
        "${whole / 60}m ${whole % 60}s"
    } else if (rem == 0) {
        "${whole}s"
    } else {
        "$whole.${rem}s"
    }
}
