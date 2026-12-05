package com.azanahmed.cadreprep.feature.directory

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

private sealed interface ExamProfileLookupState {
    data object Loading : ExamProfileLookupState
    data class Loaded(val profile: ExamProfileSummary?) : ExamProfileLookupState
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamProfileDetailScreen(
    profileId: String,
    directoryViewModel: DirectoryViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    onStartExamPractice: ((String) -> Unit)? = null,
) {
    val profileState by remember(profileId, directoryViewModel) {
        directoryViewModel.observeExamProfile(profileId)
            .map<ExamProfileSummary?, ExamProfileLookupState> { ExamProfileLookupState.Loaded(it) }
    }.collectAsStateWithLifecycle(initialValue = ExamProfileLookupState.Loading)

    val profile = (profileState as? ExamProfileLookupState.Loaded)?.profile
    val authority by remember(profile?.authorityId, directoryViewModel) {
        profile?.authorityId?.let { directoryViewModel.observeAuthority(it) } ?: flowOf(null)
    }.collectAsStateWithLifecycle(initialValue = null)
    val uriHandler = LocalUriHandler.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("exam_profile_detail_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = profile?.title ?: "Preparation Category",
                subtitle = authority?.shortName,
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
            if (profileState is ExamProfileLookupState.Loading) {
                LoadingStateView(message = "Loading preparation profile...")
            } else if (profile == null) {
                EmptyStateView(
                    title = "Preparation profile not found",
                    message = "This category is currently unavailable.",
                    actionLabel = "Go Back",
                    onActionClick = onNavigateBack,
                    modifier = Modifier.padding(16.dp),
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 760.dp),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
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
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                ) {
                                    Text(
                                        text = profile.categoryTag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = profile.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Target candidates: ${profile.targetCandidates}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = profile.description,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (onStartExamPractice != null) {
                                    PrimaryActionButton(
                                        text = "Start Exam-Specific Practice",
                                        onClick = { onStartExamPractice(profile.id) },
                                        testTag = "exam_profile_start_practice_button",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Preparation Focus Areas",
                            subtitle = "Foundational study areas mapped for general preparation practice",
                        )
                    }
                    item {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            profile.preparationFocusAreas.forEach { area ->
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                ) {
                                    Text(
                                        text = area,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("exam_profile_verification_card"),
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "Official Pattern & Marking Configuration",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = stringResource(R.string.pattern_unverified_notice),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = stringResource(R.string.official_notice_reminder),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SecondaryActionButton(
                                    text = "Consult Official Website",
                                    leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                    onClick = {
                                        runCatching { uriHandler.openUri(profile.officialSourceUrl) }
                                    },
                                    testTag = "exam_profile_open_official_url",
                                )
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            text = stringResource(R.string.disclaimer_non_affiliation_full),
                        )
                    }
                }
            }
        }
    }
}
