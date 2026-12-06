package com.azanahmed.cadreprep.feature.mockexam.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockBriefingEvent
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockBriefingViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatBigDecimalCompact
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatDurationHuman
import com.azanahmed.cadreprep.feature.mockexam.presentation.formatMockShortDate
import java.math.BigDecimal

@Composable
fun MockBriefingScreen(
    viewModel: MockBriefingViewModel,
    onNavigateBack: () -> Unit,
    onAttemptStarted: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is MockBriefingEvent.AttemptStarted -> onAttemptStarted(event.attemptId)
            }
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("mock_briefing_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Pre-Exam Briefing",
                subtitle = uiState.authority?.shortName ?: uiState.blueprint?.blueprintType?.label,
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
                LoadingStateView(message = "Loading examination briefing...")
            } else {
                val blueprint = uiState.blueprint
                if (blueprint == null) {
                    EmptyStateView(
                        title = "Mock Blueprint Unavailable",
                        message = uiState.errorMessage ?: "This examination blueprint could not be found.",
                        actionLabel = "Go Back",
                        onActionClick = onNavigateBack,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    val maxMarks = blueprint.sections.fold(BigDecimal.ZERO) { acc, sec ->
                        acc.add(sec.positiveMarks.multiply(BigDecimal(sec.questionCount)))
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .testTag("mock_briefing_list"),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        if (uiState.isDebugContentAllowed) {
                            item {
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mock_briefing_debug_banner"),
                                    shape = MaterialTheme.shapes.medium,
                                    color = CadrePrepThemeTokens.semanticColors.warningContainer,
                                    border = BorderStroke(1.dp, CadrePrepThemeTokens.semanticColors.warning),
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
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (blueprint.isOfficialVerified) {
                                            CadrePrepThemeTokens.semanticColors.successContainer
                                        } else {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        },
                                    ) {
                                        Text(
                                            text = if (blueprint.isOfficialVerified) {
                                                "Verified Official Blueprint"
                                            } else {
                                                stringResource(R.string.mock_custom_simulation_notice)
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (blueprint.isOfficialVerified) {
                                                CadrePrepThemeTokens.semanticColors.success
                                            } else {
                                                MaterialTheme.colorScheme.onSecondaryContainer
                                            },
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                    Text(
                                        text = blueprint.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = blueprint.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = "Timer begins only after you confirm the rules and tap Start Examination.",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }

                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_briefing_rules_card"),
                                shape = MaterialTheme.shapes.large,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SectionHeader(title = "Examination Parameters & Marking Rules")
                                    RuleRow("Duration", formatDurationHuman(blueprint.durationSeconds))
                                    RuleRow("Total Questions", "${blueprint.totalQuestions}")
                                    RuleRow("Maximum Marks", formatBigDecimalCompact(maxMarks))
                                    RuleRow(
                                        "Correct Answer",
                                        "+${formatBigDecimalCompact(blueprint.defaultPositiveMarks)} marks",
                                    )
                                    RuleRow(
                                        "Wrong Answer Deduction",
                                        if (blueprint.defaultNegativeMarks.compareTo(BigDecimal.ZERO) == 0) {
                                            "0 (No negative marking)"
                                        } else {
                                            "-${formatBigDecimalCompact(blueprint.defaultNegativeMarks)} marks"
                                        },
                                    )
                                    RuleRow(
                                        "Unattempted Question",
                                        "${formatBigDecimalCompact(blueprint.unattemptedMarks)} marks",
                                    )
                                    RuleRow(
                                        "Passing Criteria",
                                        blueprint.passingPercentage?.let {
                                            "${formatBigDecimalCompact(it)}%"
                                        } ?: "Not officially specified",
                                    )
                                    RuleRow(
                                        "Pause / Exit During Exam",
                                        if (blueprint.allowPauseExit) {
                                            "Allowed (timer continues running to deadline)"
                                        } else {
                                            "Continuous sitting required until submission"
                                        },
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
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    SectionHeader(
                                        title = "Sections (${blueprint.sections.size})",
                                        subtitle = if (blueprint.sectionLocked) {
                                            "Sequential section navigation locked"
                                        } else {
                                            "Navigate freely across questions and sections"
                                        },
                                    )
                                    blueprint.sections.forEach { sec ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = sec.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text(
                                                text = "${sec.questionCount} Qs (+${formatBigDecimalCompact(sec.positiveMarks)} / -${formatBigDecimalCompact(sec.negativeMarks)})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (blueprint.sources.isNotEmpty()) {
                            item {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("mock_briefing_sources_card"),
                                    shape = MaterialTheme.shapes.large,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(16.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        SectionHeader(title = "Authoritative Verification Sources")
                                        blueprint.sources.forEach { src ->
                                            Text(
                                                text = "${src.sourceTitle} • ${src.issuingAuthority}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Verified: ${formatMockShortDate(src.verificationDateEpochMs)} • ${src.applicableExamNote}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            SecondaryActionButton(
                                                text = src.officialUrl,
                                                leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                                onClick = { runCatching { uriHandler.openUri(src.officialUrl) } },
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        uiState.errorMessage?.let { err ->
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.errorContainer,
                                ) {
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp),
                                    )
                                }
                            }
                        }

                        item {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mock_briefing_confirm_row")
                                    .clickable {
                                        viewModel.setRulesConfirmed(!uiState.rulesConfirmed)
                                    },
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (uiState.rulesConfirmed) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Checkbox(
                                        checked = uiState.rulesConfirmed,
                                        onCheckedChange = viewModel::setRulesConfirmed,
                                        modifier = Modifier.testTag("mock_briefing_confirm_checkbox"),
                                    )
                                    Text(
                                        text = "I understand the timing, marking scheme, and self-assessment nature of this mock examination.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        item {
                            PrimaryActionButton(
                                text = if (uiState.isStarting) "Starting Examination..." else "Start Examination",
                                leadingIcon = Icons.Outlined.PlayArrow,
                                onClick = viewModel::startExamination,
                                enabled = uiState.canStart,
                                testTag = "mock_briefing_start_button",
                            )
                        }

                        item {
                            DisclaimerBanner(text = stringResource(R.string.disclaimer_non_affiliation_full))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RuleRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
