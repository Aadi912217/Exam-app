package com.azanahmed.cadreprep.feature.directory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.R
import com.azanahmed.cadreprep.core.designsystem.component.AuthorityCard
import com.azanahmed.cadreprep.core.designsystem.component.CadrePrepTopBar
import com.azanahmed.cadreprep.core.designsystem.component.DisclaimerBanner
import com.azanahmed.cadreprep.core.designsystem.component.EmptyStateView
import com.azanahmed.cadreprep.core.designsystem.component.ExamCard
import com.azanahmed.cadreprep.core.designsystem.component.SectionHeader
import com.azanahmed.cadreprep.core.designsystem.component.SelectionChip
import com.azanahmed.cadreprep.core.model.ExamCategory

@Composable
fun DirectoryScreen(
    viewModel: DirectoryViewModel,
    onAuthorityClick: (String) -> Unit,
    onExamProfileClick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CadrePrepTopBar(
                title = "Examination Directory",
                subtitle = "Authorities, regional categories & verified sources",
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
                    .widthIn(max = 800.dp),
            ) {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = viewModel::onSearchQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("directory_search_input"),
                    singleLine = true,
                    placeholder = { Text("Search FPSC, PPSC, NTS, ETEA, KPPSC, GB...") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { viewModel.onSearchQueryChange("") },
                                modifier = Modifier.testTag("directory_clear_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Clear,
                                    contentDescription = stringResource(R.string.cd_clear_search),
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
                            label = "All",
                            selected = uiState.selectedCategory == null,
                            onClick = { viewModel.onCategorySelected(null) },
                            testTag = "category_chip_ALL",
                        )
                    }
                    items(ExamCategory.entries) { category ->
                        SelectionChip(
                            label = category.displayName,
                            selected = uiState.selectedCategory == category,
                            onClick = { viewModel.onCategorySelected(category) },
                            testTag = "category_chip_${category.name}",
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("directory_results_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (uiState.isLoading) {
                        item {
                            com.azanahmed.cadreprep.core.designsystem.component.LoadingStateView(
                                message = "Loading examination directory...",
                            )
                        }
                    } else if (uiState.authorities.isEmpty() && uiState.preparationProfiles.isEmpty()) {
                        item {
                            EmptyStateView(
                                title = "No matching examinations found",
                                message = "Try clearing your search query or switching back to All categories.",
                                icon = Icons.Outlined.SearchOff,
                                actionLabel = "Clear Filters",
                                actionTestTag = "directory_clear_filters_button",
                                onActionClick = viewModel::clearFilters,
                                testTag = "directory_empty_search",
                            )
                        }
                    } else {
                        if (uiState.authorities.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Authorities & Regional Categories",
                                    subtitle = "${uiState.authorities.size} directory record(s)",
                                )
                            }
                            items(
                                items = uiState.authorities,
                                key = { it.id },
                            ) { authority ->
                                AuthorityCard(
                                    authority = authority,
                                    isPinned = authority.id in uiState.pinnedAuthorityIds,
                                    onClick = { onAuthorityClick(authority.id) },
                                )
                            }
                        }

                        if (uiState.preparationProfiles.isNotEmpty()) {
                            item {
                                SectionHeader(
                                    title = "Preparation Categories",
                                    subtitle = "Pattern configurations require official-source verification before activation",
                                )
                            }
                            items(
                                items = uiState.preparationProfiles,
                                key = { it.id },
                            ) { profile ->
                                ExamCard(
                                    profile = profile,
                                    onClick = { onExamProfileClick(profile.id) },
                                )
                            }
                        }
                    }

                    item {
                        DisclaimerBanner(
                            title = "Official Source Reminder",
                            text = "${stringResource(R.string.official_notice_reminder)} ${stringResource(R.string.disclaimer_non_affiliation_short)}",
                            testTag = "directory_disclaimer_banner",
                        )
                    }
                }
            }
        }
    }
}
