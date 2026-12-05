package com.azanahmed.cadreprep.feature.directory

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.datastore.PreferencesRepository
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.ExamCard
import com.azanahmed.cadreprep.core.designsystem.component.PrimaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SecondaryActionButton
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import kotlinx.coroutines.launch

import androidx.compose.runtime.remember
import kotlinx.coroutines.flow.map
import com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView

private sealed interface AuthorityLookupState {
    data object Loading : AuthorityLookupState
    data class Loaded(val authority: com.azanahmed.cadreprep.core.model.ExaminationAuthority?) : AuthorityLookupState
}

@Composable
fun AuthorityDetailScreen(
    authorityId: String,
    directoryViewModel: DirectoryViewModel,
    preferencesRepository: PreferencesRepository,
    onNavigateBack: () -> Unit,
    onExamProfileClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val authorityState by remember(authorityId, directoryViewModel) {
        directoryViewModel.observeAuthority(authorityId)
            .map<com.azanahmed.cadreprep.core.model.ExaminationAuthority?, AuthorityLookupState> {
                AuthorityLookupState.Loaded(it)
            }
    }.collectAsStateWithLifecycle(initialValue = AuthorityLookupState.Loading)

    val profiles by remember(authorityId, directoryViewModel) {
        directoryViewModel.observeProfilesForAuthority(authorityId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val authority = (authorityState as? AuthorityLookupState.Loaded)?.authority
    val prefs by preferencesRepository.userPreferences.collectAsStateWithLifecycle(
        initialValue = com.azanahmed.cadreprep.core.model.UserPreferences(),
    )
    val isPinned = authorityId in prefs.selectedExamIds
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("authority_detail_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = authority?.shortName ?: "Authority Detail",
                subtitle = authority?.classificationLabel,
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
            if (authorityState is AuthorityLookupState.Loading) {
                LoadingStateView(message = "Loading authority details...")
            } else if (authority == null) {
                EmptyStateView(
                    title = "Authority record not found",
                    message = "This directory entry is unavailable.",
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
                                        text = "${authority.category.displayName} • ${authority.classificationLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                                Text(
                                    text = authority.fullName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = authority.summary,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                PrimaryActionButton(
                                    text = if (isPinned) "Pinned to My Interests" else "Pin to My Interests",
                                    leadingIcon = if (isPinned) {
                                        Icons.Outlined.BookmarkAdded
                                    } else {
                                        Icons.Outlined.BookmarkBorder
                                    },
                                    onClick = {
                                        scope.launch {
                                            preferencesRepository.toggleExamSelection(authority.id)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTag = "pin_authority_toggle",
                                )
                            }
                        }
                    }

                    // Honest pattern verification notice
                    item {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("authority_pattern_notice"),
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
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "Examination Pattern Status",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = authority.verificationNotice,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = stringResource(R.string.official_notice_reminder),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    // Official source URLs
                    item {
                        SectionHeader(
                            title = "Authoritative Official References",
                            subtitle = "Always verify current advertisements and rules directly",
                        )
                    }
                    itemsIndexed(authority.officialSources) { index, source ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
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
                                    text = source.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = source.url,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                                Text(
                                    text = source.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                SecondaryActionButton(
                                    text = "Open Official Website",
                                    leadingIcon = Icons.AutoMirrored.Outlined.OpenInNew,
                                    onClick = { runCatching { uriHandler.openUri(source.url) } },
                                    testTag = "open_official_url_$index",
                                )
                            }
                        }
                    }

                    // Linked preparation categories
                    if (profiles.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Preparation Categories",
                                subtitle = "Tap a category to review focus areas",
                            )
                        }
                        itemsIndexed(profiles) { _, profile ->
                            ExamCard(
                                profile = profile,
                                onClick = { onExamProfileClick(profile.id) },
                            )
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
