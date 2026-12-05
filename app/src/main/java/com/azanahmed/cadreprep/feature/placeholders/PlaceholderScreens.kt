package com.azanahmed.cadreprep.feature.placeholders

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton

@Composable
fun PracticePlaceholderScreen(
    onOpenExamsDirectory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FeaturePlaceholderScaffold(
        title = "Practice",
        subtitle = "Subject & topic drills",
        emptyTitle = "Subject & Topic Practice Is Being Prepared",
        emptyMessage = "Subject-wise, topic-wise, difficulty-based, and exam-specific MCQ practice with detailed explanations is planned for Phase 2. Explore the Examination Directory in the meantime.",
        icon = Icons.AutoMirrored.Outlined.MenuBook,
        ctaLabel = "Explore Examination Directory",
        ctaTestTag = "placeholder_practice_to_exams_button",
        screenTestTag = "practice_placeholder_screen",
        onPrimaryAction = onOpenExamsDirectory,
        modifier = modifier,
    )
}

@Composable
fun MocksPlaceholderScreen(
    onOpenExamsDirectory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FeaturePlaceholderScaffold(
        title = "Mocks",
        subtitle = "Timed examination simulations",
        emptyTitle = "Realistic Mock Simulations Are Coming",
        emptyMessage = "Configurable timed mock examinations with section navigation, question palettes, mark-for-review, and verified marking rules are scheduled for Phase 3.",
        icon = Icons.AutoMirrored.Outlined.Assignment,
        ctaLabel = "Browse Examination Authorities",
        ctaTestTag = "placeholder_mocks_to_exams_button",
        screenTestTag = "mocks_placeholder_screen",
        onPrimaryAction = onOpenExamsDirectory,
        modifier = modifier,
    )
}

@Composable
fun ProgressPlaceholderScreen(
    onOpenExamsDirectory: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FeaturePlaceholderScaffold(
        title = "Progress",
        subtitle = "Analytics & revision workspace",
        emptyTitle = "Analytics & Revision Tools Will Unlock Soon",
        emptyMessage = "Performance trends, weak-topic diagnostics, mistake retries, and bookmark revision will become available in Phase 4 once practice and mock attempts are active.",
        icon = Icons.Outlined.Analytics,
        ctaLabel = "Go to Examination Directory",
        ctaTestTag = "placeholder_progress_to_exams_button",
        screenTestTag = "progress_placeholder_screen",
        onPrimaryAction = onOpenExamsDirectory,
        secondaryCtaLabel = "Manage Preferences & Theme",
        secondaryCtaTestTag = "placeholder_progress_to_settings_button",
        onSecondaryAction = onOpenSettings,
        topBarActions = {
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier.testTag("progress_settings_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                )
            }
        },
        modifier = modifier,
    )
}

@Composable
private fun FeaturePlaceholderScaffold(
    title: String,
    subtitle: String,
    emptyTitle: String,
    emptyMessage: String,
    icon: ImageVector,
    ctaLabel: String,
    ctaTestTag: String,
    screenTestTag: String,
    onPrimaryAction: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryCtaLabel: String? = null,
    secondaryCtaTestTag: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    topBarActions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag(screenTestTag),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = title,
                subtitle = subtitle,
                actions = topBarActions,
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                EmptyStateView(
                    title = emptyTitle,
                    message = emptyMessage,
                    icon = icon,
                    actionLabel = ctaLabel,
                    actionTestTag = ctaTestTag,
                    onActionClick = onPrimaryAction,
                )
                if (secondaryCtaLabel != null && onSecondaryAction != null) {
                    SecondaryActionButton(
                        text = secondaryCtaLabel,
                        onClick = onSecondaryAction,
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                        testTag = secondaryCtaTestTag,
                    )
                }
                DisclaimerBanner(
                    text = stringResource(R.string.disclaimer_non_affiliation_short),
                )
            }
        }
    }
}
