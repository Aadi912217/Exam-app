package com.azanahmed.cadreprep.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DailyGoalCard
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.OverallSyncStatus
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.feature.analytics.domain.RecommendationType
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptStatus
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatBigDecimalCompact
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatCountdownMmSs
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatDurationHuman
import com.azanahmed.cadreprep.feature.practice.formatDurationMs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenExamsDirectory: () -> Unit,
    onOpenAuthority: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPractice: () -> Unit,
    onResumeSession: (String) -> Unit,
    modifier: Modifier = Modifier,
    onOpenMocks: () -> Unit = {},
    onResumeMockAttempt: (String) -> Unit = {},
    onOpenMockResult: (String) -> Unit = {},
    onOpenDailyChallenge: () -> Unit = {},
    onOpenMistakes: () -> Unit = {},
    onOpenAnalytics: () -> Unit = {},
    onOpenPracticeSetup: (mode: PracticeMode, subjectId: String?, topicId: String?) -> Unit = { _, _, _ -> },
    onOpenPracticeResult: (String) -> Unit = {},
    onOpenAccount: () -> Unit = {},
    onOpenContentPacks: () -> Unit = {},
    aiTutorEnabled: Boolean = true,
    onOpenAiHub: () -> Unit = {},
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = stringResource(R.string.app_name),
                subtitle = stringResource(R.string.brand_tagline),
                actions = {
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("home_settings_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                        )
                    }
                },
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
                LoadingStateView(message = "Loading your workspace...")
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp)
                        .testTag("home_dashboard_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // 1 & 2. Greeting header + CadrePrep workspace & sync status
                    item {
                        val profile = uiState.accountProfile
                        val sync = uiState.syncStatus
                        val syncHint = when {
                            profile.isGuest -> "Guest preparation workspace • Offline ready"
                            sync.overallStatus == OverallSyncStatus.UP_TO_DATE -> "Cloud synced • Offline ready"
                            sync.overallStatus == OverallSyncStatus.SYNCING -> "Syncing progress..."
                            sync.pendingOpsCount > 0 -> "${sync.pendingOpsCount} update(s) queued offline"
                            else -> "Google account connected"
                        }
                        Card(
                            onClick = onOpenAccount,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_workspace_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                            ),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(18.dp),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_cadreprep_mark_1796470955836),
                                    contentDescription = stringResource(R.string.cd_app_logo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(MaterialTheme.shapes.medium),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = if (profile.isGuest) {
                                            "Assalam-o-Alaikum, Candidate"
                                        } else {
                                            "Assalam-o-Alaikum, ${profile.displayLabel}"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Text(
                                        text = syncHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f),
                                    )
                                }
                                Surface(
                                    onClick = onOpenAccount,
                                    modifier = Modifier.testTag("home_account_chip"),
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.16f),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CloudDone,
                                            contentDescription = stringResource(R.string.account_settings_title),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = if (profile.isGuest) "Guest" else "Synced",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Active mock attempt Resume card when IN_PROGRESS mock exists
                    uiState.activeMockAttempt?.let { activeMock ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_resume_mock_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Continue Mock Examination",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = activeMock.title,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    Text(
                                        text = "Q${activeMock.currentQuestionIndex + 1}/${activeMock.totalQuestions} • ${formatCountdownMmSs(activeMock.lastKnownRemainingMs)} remaining",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                    PrimaryActionButton(
                                        text = "Resume Mock Exam",
                                        leadingIcon = Icons.Outlined.Timer,
                                        onClick = { onResumeMockAttempt(activeMock.attemptId) },
                                        testTag = "home_resume_mock_button",
                                    )
                                }
                            }
                        }
                    }

                    // Active session Resume card when IN_PROGRESS session exists
                    uiState.inProgressSession?.let { activeSession ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_resume_practice_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        text = "Continue Practice",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                    Text(
                                        text = activeSession.title,
                                        style = MaterialTheme.typography.titleLarge,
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
                                        testTag = "home_resume_practice_button",
                                    )
                                }
                            }
                        }
                    }

                    // 3. Selected examination summary
                    item {
                        SectionHeader(
                            title = "Selected Examinations",
                            subtitle = if (uiState.selectedAuthorities.isEmpty()) {
                                "No examination interests pinned yet"
                            } else {
                                "${uiState.selectedAuthorities.size} pinned examination pathway(s)"
                            },
                            actionLabel = "Edit",
                            actionTestTag = "home_edit_exams_button",
                            onActionClick = onOpenSettings,
                        )
                    }
                    item {
                        if (uiState.selectedAuthorities.isEmpty()) {
                            EmptyStateView(
                                title = "Choose your target examinations",
                                message = "Pin FPSC, PPSC, NTS, ETEA, KPPSC, or Gilgit-Baltistan Recruitment from the directory or Settings.",
                                icon = Icons.Outlined.AutoStories,
                                actionLabel = "Browse Exam Directory",
                                actionTestTag = "home_empty_exams_cta",
                                onActionClick = onOpenExamsDirectory,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                uiState.selectedAuthorities.forEach { authority ->
                                    Surface(
                                        onClick = { onOpenAuthority(authority.id) },
                                        modifier = Modifier.testTag("home_selected_exam_${authority.id}"),
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                                    ) {
                                        Text(
                                            text = authority.shortName,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Daily study goal card (real local today practice answer count)
                    item {
                        DailyGoalCard(
                            dailyTargetQuestions = uiState.dailyQuestionTarget,
                            completedTodayQuestions = uiState.todayAnsweredCount,
                            statusMessage = if (uiState.todayAnsweredCount == 0) {
                                "No practice answers recorded today yet. Start a session in the Practice Engine."
                            } else if (uiState.todayAnsweredCount >= uiState.dailyQuestionTarget) {
                                "Daily goal reached (${uiState.todayAnsweredCount} questions practiced today)."
                            } else {
                                "${uiState.dailyQuestionTarget - uiState.todayAnsweredCount} more question(s) to reach today's target."
                            },
                            onEditGoalClick = onOpenSettings,
                        )
                    }

                    // 5. Practice & Preparation card
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_continue_prep_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Practice & Preparation",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = "Drill by Subject, Topic, Difficulty, or Exam.",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = if (uiState.isDebugContentAllowed && uiState.availableQuestionCount > 0) {
                                        "${uiState.availableQuestionCount} development sample MCQs available offline with explanations and bookmarking."
                                    } else if (uiState.availableQuestionCount > 0) {
                                        "${uiState.availableQuestionCount} verified MCQs available offline."
                                    } else {
                                        "Browse subjects, topics, and examination pathways while verified question packs are finalized."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PrimaryActionButton(
                                    text = "Start Practice",
                                    leadingIcon = Icons.Outlined.PlayArrow,
                                    onClick = onOpenPractice,
                                    testTag = "home_start_practice_button",
                                )
                                SecondaryActionButton(
                                    text = "Open Examination Directory",
                                    onClick = onOpenExamsDirectory,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "home_open_directory_button",
                                )
                                SecondaryActionButton(
                                    text = if (uiState.installedPacksCount > 0) {
                                        "Offline Content Packs (${uiState.installedPacksCount} installed)"
                                    } else {
                                        "Browse Free Offline Content Packs"
                                    },
                                    leadingIcon = Icons.Outlined.DownloadForOffline,
                                    onClick = onOpenContentPacks,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "home_open_packs_button",
                                )
                            }
                        }
                    }

                    // 5b. Timed Mock Examinations shortcut card + Recent Mock Result
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_mocks_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = "Mock Examinations",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = "Timed Competitive Exam Simulations",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Configure duration, question count, negative marking rules, question palette, and post-exam answer review.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SecondaryActionButton(
                                    text = "Open Mock Exams Hub",
                                    leadingIcon = Icons.AutoMirrored.Outlined.Assignment,
                                    onClick = onOpenMocks,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "home_start_mock_button",
                                )
                            }
                        }
                    }

                    uiState.latestCompletedPractice?.let { recentPractice ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_recent_practice_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Recent ${recentPractice.practiceMode.title}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = recentPractice.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = "${recentPractice.correctCount}/${recentPractice.totalQuestions} correct (${recentPractice.accuracyPercent}%) • ${formatDurationMs(recentPractice.accumulatedTimeMs)}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    SecondaryActionButton(
                                        text = "Review Session",
                                        onClick = { onOpenPracticeResult(recentPractice.sessionId) },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "home_recent_practice_button",
                                    )
                                }
                            }
                        }
                    }

                    uiState.latestSubmittedMock?.let { recentMock ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_recent_mock_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = if (recentMock.status == MockAttemptStatus.AUTO_SUBMITTED) {
                                            "Recent Mock Result • Auto-Submitted"
                                        } else {
                                            "Recent Mock Result"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = recentMock.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    val netText = recentMock.rawScore?.let { formatBigDecimalCompact(it) } ?: "0"
                                    val maxText = recentMock.maxScore?.let { formatBigDecimalCompact(it) } ?: "0"
                                    val pctText = recentMock.percentageScore?.let { formatBigDecimalCompact(it) } ?: "0"
                                    Text(
                                        text = "Score: $netText / $maxText ($pctText%) • ${recentMock.totalQuestions} questions • ${formatDurationHuman(recentMock.timeUsedSeconds)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    SecondaryActionButton(
                                        text = "View Result & Review",
                                        onClick = { onOpenMockResult(recentMock.attemptId) },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "home_recent_mock_button",
                                    )
                                }
                            }
                        }
                    }

                    // 6. Core Subjects
                    item {
                        SectionHeader(
                            title = "Core Subjects",
                            subtitle = "${uiState.coreSubjects.size} structured subject taxonomies",
                            actionLabel = "Practice",
                            actionTestTag = "home_subjects_practice_action",
                            onActionClick = onOpenPractice,
                        )
                    }
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    uiState.coreSubjects.forEach { subject ->
                                        Surface(
                                            shape = MaterialTheme.shapes.small,
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                        ) {
                                            Text(
                                                text = subject,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (uiState.isDebugContentAllowed && uiState.availableQuestionCount > 0) {
                                        "Development sample content — pending independent editorial review."
                                    } else {
                                        "Verified production question packs will populate subjects once editorial review completes."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    // 7. Interactive Daily Challenge + PKT Streak section
                    item {
                        val challenge = uiState.dailyChallenge
                        val streak = uiState.streak
                        val semantic = CadrePrepThemeTokens.semanticColors
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_daily_challenge_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.CalendarToday,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .padding(10.dp)
                                                .size(20.dp),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = "Daily Challenge",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = when {
                                                challenge == null || !challenge.isAvailable -> {
                                                    challenge?.unavailableReason
                                                        ?: "Requires at least 10 eligible non-expired questions."
                                                }
                                                challenge.status == DailyChallengeStatus.COMPLETED -> {
                                                    "Completed today • ${challenge.correctCount}/${challenge.questionCount} correct (${challenge.accuracyPercent}%)"
                                                }
                                                challenge.status == DailyChallengeStatus.IN_PROGRESS -> {
                                                    "In progress • ${challenge.answeredCount}/${challenge.questionCount} answered"
                                                }
                                                else -> {
                                                    "${challenge.questionCount} mixed questions ready for ${challenge.dateKey} (PKT)"
                                                }
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (streak.currentStreakDays > 0) {
                                            semantic.warningContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.LocalFireDepartment,
                                                contentDescription = null,
                                                tint = if (streak.currentStreakDays > 0) {
                                                    semantic.warning
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "${streak.currentStreakDays}d",
                                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                                color = if (streak.currentStreakDays > 0) {
                                                    semantic.warning
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.testTag("home_streak_badge"),
                                            )
                                        }
                                    }
                                }

                                SecondaryActionButton(
                                    text = when {
                                        challenge == null || !challenge.isAvailable -> "View Daily Challenge Status"
                                        challenge.status == DailyChallengeStatus.COMPLETED -> "View Daily Challenge & Streak"
                                        challenge.status == DailyChallengeStatus.IN_PROGRESS -> "Continue Daily Challenge"
                                        else -> "Open Daily Challenge"
                                    },
                                    onClick = onOpenDailyChallenge,
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "home_daily_challenge_button",
                                )
                            }
                        }
                    }

                    // 7b. Deterministic Recommended Practice
                    uiState.recommendedPractice?.let { rec ->
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_recommended_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Recommended Next Step",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = rec.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = rec.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    PrimaryActionButton(
                                        text = rec.actionLabel,
                                        onClick = {
                                            when (rec.type) {
                                                RecommendationType.MISTAKES_REVISION -> onOpenMistakes()
                                                RecommendationType.WEAK_TOPIC -> {
                                                    onOpenPracticeSetup(PracticeMode.TOPIC, rec.subjectId, rec.topicId)
                                                }
                                                RecommendationType.DAILY_CHALLENGE -> onOpenDailyChallenge()
                                                RecommendationType.LEAST_PRACTICED_SUBJECT -> {
                                                    onOpenPracticeSetup(PracticeMode.SUBJECT, rec.subjectId, null)
                                                }
                                            }
                                        },
                                        testTag = "home_recommended_action_button",
                                    )
                                }
                            }
                        }
                    }

                    // 8. Examination shortcuts
                    item {
                        SectionHeader(
                            title = "Examination Shortcuts",
                            actionLabel = "View All",
                            actionTestTag = "home_shortcuts_view_all",
                            onActionClick = onOpenExamsDirectory,
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            uiState.allAuthorities.forEach { authority ->
                                SecondaryActionButton(
                                    text = authority.shortName,
                                    onClick = { onOpenAuthority(authority.id) },
                                    testTag = "home_shortcut_${authority.id}",
                                )
                            }
                        }
                    }

                    // 9. Live Progress Overview card linking to Analytics & Mistakes Hub
                    item {
                        val summary = uiState.progressSummary
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_progress_overview_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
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
                                    Text(
                                        text = "Progress Overview",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (summary.totalAnsweredEvents > 0) {
                                            "${summary.totalAnsweredEvents} answered • ${summary.accuracyPercent.roundToInt()}%"
                                        } else {
                                            "0 attempted"
                                        },
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Text(
                                    text = if (summary.hasActivity) {
                                        "Study time: ${formatDurationMs(summary.totalStudyTimeMs)} • ${summary.activeMistakesCount} mistake(s) due • ${summary.masteredCount} mastered"
                                    } else {
                                        "Complete a Practice drill, Daily Challenge, or Mock Exam to see cross-session accuracy and weak topics."
                                    },
                                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    OutlinedButton(
                                        onClick = onOpenAnalytics,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_open_analytics_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Analytics,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text("Analytics")
                                    }
                                    OutlinedButton(
                                        onClick = onOpenMistakes,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("home_open_mistakes_button"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Replay,
                                            contentDescription = null,
                                            modifier = Modifier.padding(end = 6.dp),
                                        )
                                        Text("Mistakes (${summary.activeMistakesCount})")
                                    }
                                }
                            }
                        }
                    }

                    if (aiTutorEnabled) {
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("home_ai_tutor_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                ),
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
                                            text = "AI Study Assistant",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    Text(
                                        text = "Generate 3–7 day study plans, topic revision sheets, or inspect your saved AI study library offline.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    SecondaryActionButton(
                                        text = "Open AI Study Assistant",
                                        leadingIcon = Icons.Outlined.AutoAwesome,
                                        onClick = onOpenAiHub,
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "home_open_ai_hub_button",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            text = stringResource(R.string.disclaimer_non_affiliation_short),
                        )
                    }
                }
            }
        }
    }
}
