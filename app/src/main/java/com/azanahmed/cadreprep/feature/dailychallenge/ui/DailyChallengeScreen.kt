package com.azanahmed.cadreprep.feature.dailychallenge.ui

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Today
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.feature.dailychallenge.domain.DailyChallengeSummary
import com.azanahmed.cadreprep.feature.dailychallenge.domain.StreakSummary
import com.azanahmed.cadreprep.feature.dailychallenge.presentation.DailyChallengeViewModel
import com.azanahmed.cadreprep.feature.practice.formatDurationMs

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DailyChallengeScreen(
    viewModel: DailyChallengeViewModel,
    onNavigateBack: () -> Unit,
    onOpenPracticeSession: (String) -> Unit,
    onViewChallengeResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("daily_challenge_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Daily Challenge",
                subtitle = "10 daily mixed MCQs • Asia/Karachi (PKT)",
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
                LoadingStateView(message = "Preparing today's challenge...")
            } else {
                val today = uiState.todayChallenge
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 800.dp)
                        .testTag("daily_challenge_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (today != null && today.isAvailable && today.isDevelopmentContent) {
                        item {
                            DisclaimerBanner(
                                title = "Development Sample Content",
                                text = "Today's Daily Challenge uses development sample MCQs — pending independent editorial review.",
                                testTag = "daily_challenge_debug_banner",
                            )
                        }
                    }

                    uiState.errorMessage?.let { error ->
                        item {
                            Text(
                                text = error,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    item {
                        StreakOverviewCard(streak = uiState.streak)
                    }

                    item {
                        if (today == null || !today.isAvailable) {
                            EmptyStateView(
                                title = "Daily Challenge Unavailable",
                                message = today?.unavailableReason
                                    ?: "At least 10 eligible non-expired questions are required for today's Daily Challenge.",
                                icon = Icons.Outlined.Today,
                                testTag = "daily_challenge_unavailable_card",
                            )
                        } else {
                            TodayChallengeCard(
                                summary = today,
                                isLaunching = uiState.isLaunching,
                                onAction = {
                                    viewModel.startOrResumeChallenge(
                                        onOpenSession = onOpenPracticeSession,
                                        onViewResult = onViewChallengeResult,
                                    )
                                },
                            )
                        }
                    }

                    if (uiState.recentHistory.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Recent Daily Challenges",
                                subtitle = "Completed challenges contribute to your PKT streak",
                            )
                        }
                        items(
                            items = uiState.recentHistory,
                            key = { it.dateKey },
                        ) { entry ->
                            ChallengeHistoryCard(
                                summary = entry,
                                onOpenResult = {
                                    entry.practiceSessionId?.let(onViewChallengeResult)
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
private fun StreakOverviewCard(streak: StreakSummary) {
    val semantic = CadrePrepThemeTokens.semanticColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_streak_card"),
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalFireDepartment,
                        contentDescription = null,
                        tint = if (streak.currentStreakDays > 0) semantic.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${streak.currentStreakDays} Day Streak",
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("daily_challenge_current_streak_text"),
                    )
                }
                Text(
                    text = "Best ${streak.longestStreakDays}d • ${streak.totalCompletedDays} completed",
                    style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                streak.recentDays.forEach { day ->
                    val bg = when {
                        day.isCompleted -> semantic.successContainer
                        day.isToday -> MaterialTheme.colorScheme.primaryContainer
                        else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                    }
                    val fg = when {
                        day.isCompleted -> semantic.success
                        day.isToday -> MaterialTheme.colorScheme.onPrimaryContainer
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("streak_day_${day.dateKey}"),
                        shape = MaterialTheme.shapes.small,
                        color = bg,
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = day.shortLabel.take(6),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = fg,
                                maxLines = 1,
                            )
                            Text(
                                text = if (day.isCompleted) "Done" else if (day.isToday) "Today" else "—",
                                style = MaterialTheme.typography.labelSmall,
                                color = fg,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TodayChallengeCard(
    summary: DailyChallengeSummary,
    isLaunching: Boolean,
    onAction: () -> Unit,
) {
    val semantic = CadrePrepThemeTokens.semanticColors
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_today_card"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (summary.status == DailyChallengeStatus.COMPLETED) semantic.success else MaterialTheme.colorScheme.primary,
        ),
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Today's Set • ${summary.dateKey}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${summary.questionCount} questions • ${summary.status.label}",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (summary.status == DailyChallengeStatus.COMPLETED) {
                    Icon(
                        imageVector = Icons.Outlined.CheckCircle,
                        contentDescription = "Challenge completed",
                        tint = semantic.success,
                    )
                }
            }

            if (summary.subjectMix.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    summary.subjectMix.forEach { mix ->
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                        ) {
                            Text(
                                text = "${mix.subjectName} (${mix.questionCount})",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (summary.status != DailyChallengeStatus.NOT_STARTED) {
                Text(
                    text = "Score: ${summary.correctCount} correct • ${summary.wrongCount} wrong • ${summary.unansweredCount} unanswered • ${formatDurationMs(summary.durationMs)}",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            when (summary.status) {
                DailyChallengeStatus.NOT_STARTED -> {
                    PrimaryActionButton(
                        text = if (isLaunching) "Starting Challenge..." else "Start Daily Challenge",
                        leadingIcon = Icons.Outlined.PlayArrow,
                        enabled = !isLaunching,
                        onClick = onAction,
                        testTag = "daily_challenge_action_button",
                    )
                }
                DailyChallengeStatus.IN_PROGRESS -> {
                    PrimaryActionButton(
                        text = if (isLaunching) "Resuming..." else "Continue Challenge",
                        leadingIcon = Icons.Outlined.PlayArrow,
                        enabled = !isLaunching,
                        onClick = onAction,
                        testTag = "daily_challenge_action_button",
                    )
                }
                DailyChallengeStatus.COMPLETED -> {
                    SecondaryActionButton(
                        text = "View Result & Explanations (${summary.accuracyPercent}%)",
                        leadingIcon = Icons.Outlined.Assessment,
                        enabled = summary.practiceSessionId != null && !isLaunching,
                        onClick = onAction,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "daily_challenge_action_button",
                    )
                }
            }
        }
    }
}

@Composable
private fun ChallengeHistoryCard(
    summary: DailyChallengeSummary,
    onOpenResult: () -> Unit,
) {
    Card(
        onClick = { if (summary.practiceSessionId != null) onOpenResult() },
        enabled = summary.practiceSessionId != null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_history_${summary.dateKey}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = summary.dateKey,
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${summary.status.label} • ${summary.correctCount}/${summary.questionCount} correct",
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = formatDurationMs(summary.durationMs),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
