package com.azanahmed.cadreprep.feature.mockexam.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.azanahmed.cadreprep.core.designsystem.theme.CadrePrepThemeTokens
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptQuestion
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptSection
import com.azanahmed.cadreprep.feature.mockexam.domain.MockPaletteState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuestionPaletteSheet(
    questions: List<MockAttemptQuestion>,
    sections: List<MockAttemptSection>,
    currentIndex: Int,
    selectedSectionFilter: Int?,
    answeredCount: Int,
    unvisitedCount: Int,
    markedCount: Int,
    answeredAndMarkedCount: Int,
    onSelectSectionFilter: (Int?) -> Unit,
    onJumpToQuestion: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val visibleQuestions = if (selectedSectionFilter == null) {
        questions
    } else {
        questions.filter { it.sectionIndex == selectedSectionFilter }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("mock_question_palette_sheet"),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "Question Palette (${questions.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Tap any number to jump directly",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("mock_palette_close_button"),
                ) {
                    Text("Close")
                }
            }

            // Accessible legend with distinct shapes, icons, and text labels (never color-only)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                LegendBadge(
                    label = "Answered ($answeredCount)",
                    state = MockPaletteState.ANSWERED,
                    isCurrent = false,
                )
                LegendBadge(
                    label = "Marked ($markedCount)",
                    state = MockPaletteState.MARKED,
                    isCurrent = false,
                )
                LegendBadge(
                    label = "Ans+Marked ($answeredAndMarkedCount)",
                    state = MockPaletteState.ANSWERED_AND_MARKED,
                    isCurrent = false,
                )
                LegendBadge(
                    label = "Unvisited ($unvisitedCount)",
                    state = MockPaletteState.UNVISITED,
                    isCurrent = false,
                )
                LegendBadge(
                    label = "Current",
                    state = MockPaletteState.UNVISITED,
                    isCurrent = true,
                )
            }

            if (sections.size > 1) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSectionFilter == null,
                            onClick = { onSelectSectionFilter(null) },
                            label = { Text("All Sections") },
                            modifier = Modifier.testTag("mock_palette_section_all"),
                        )
                    }
                    items(sections, key = { it.sectionId }) { sec ->
                        FilterChip(
                            selected = selectedSectionFilter == sec.orderIndex,
                            onClick = { onSelectSectionFilter(sec.orderIndex) },
                            label = { Text("${sec.title} (${sec.questionCount})") },
                            modifier = Modifier.testTag("mock_palette_section_${sec.orderIndex}"),
                        )
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 52.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 160.dp, max = 340.dp)
                    .testTag("mock_palette_grid"),
                contentPadding = PaddingValues(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(visibleQuestions, key = { it.question.questionId }) { item ->
                    val isCurrent = item.orderIndex == currentIndex
                    PaletteCell(
                        questionNumber = item.orderIndex + 1,
                        state = item.paletteState,
                        isCurrent = isCurrent,
                        sectionTitle = item.sectionTitle,
                        onClick = { onJumpToQuestion(item.orderIndex) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LegendBadge(
    label: String,
    state: MockPaletteState,
    isCurrent: Boolean,
) {
    val containerColor = paletteContainerColor(state, isCurrent)
    val borderColor = paletteBorderColor(state, isCurrent)
    Surface(
        shape = paletteShape(state, isCurrent),
        color = containerColor,
        border = BorderStroke(if (isCurrent) 2.dp else 1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaletteStateGlyph(state = state, isCurrent = isCurrent, modifier = Modifier.size(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = paletteContentColor(state, isCurrent),
            )
        }
    }
}

@Composable
private fun PaletteCell(
    questionNumber: Int,
    state: MockPaletteState,
    isCurrent: Boolean,
    sectionTitle: String,
    onClick: () -> Unit,
) {
    val containerColor = paletteContainerColor(state, isCurrent)
    val contentColor = paletteContentColor(state, isCurrent)
    val borderColor = paletteBorderColor(state, isCurrent)
    val stateText = state.label + if (isCurrent) ", Current question" else ""

    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(52.dp)
            .testTag("mock_palette_item_$questionNumber")
            .semantics {
                contentDescription = "Question $questionNumber, $sectionTitle, $stateText"
                selected = isCurrent
            },
        shape = paletteShape(state, isCurrent),
        color = containerColor,
        border = BorderStroke(if (isCurrent) 2.5.dp else 1.dp, borderColor),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(4.dp),
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = questionNumber.toString(),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                        fontFeatureSettings = "tnum",
                    ),
                    color = contentColor,
                )
                PaletteStateGlyph(
                    state = state,
                    isCurrent = isCurrent,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
    }
}

@Composable
private fun PaletteStateGlyph(
    state: MockPaletteState,
    isCurrent: Boolean,
    modifier: Modifier = Modifier,
) {
    val tint = paletteContentColor(state, isCurrent)
    when (state) {
        MockPaletteState.UNVISITED -> if (isCurrent) {
            Text(text = "•", style = MaterialTheme.typography.labelSmall, color = tint)
        }
        MockPaletteState.ANSWERED -> Icon(
            imageVector = Icons.Outlined.Check,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        MockPaletteState.MARKED -> Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
        MockPaletteState.ANSWERED_AND_MARKED -> Icon(
            imageVector = Icons.Outlined.BookmarkAdded,
            contentDescription = null,
            tint = tint,
            modifier = modifier,
        )
    }
}

private fun paletteShape(state: MockPaletteState, isCurrent: Boolean) = when {
    isCurrent -> RoundedCornerShape(12.dp)
    state == MockPaletteState.ANSWERED -> CircleShape
    state == MockPaletteState.ANSWERED_AND_MARKED -> RoundedCornerShape(14.dp)
    else -> RoundedCornerShape(8.dp)
}

@Composable
private fun paletteContainerColor(state: MockPaletteState, isCurrent: Boolean) = when {
    state == MockPaletteState.ANSWERED -> CadrePrepThemeTokens.semanticColors.successContainer
    state == MockPaletteState.MARKED -> CadrePrepThemeTokens.semanticColors.warningContainer
    state == MockPaletteState.ANSWERED_AND_MARKED -> MaterialTheme.colorScheme.secondaryContainer
    isCurrent -> MaterialTheme.colorScheme.primaryContainer
    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
}

@Composable
private fun paletteContentColor(state: MockPaletteState, isCurrent: Boolean) = when {
    state == MockPaletteState.ANSWERED -> CadrePrepThemeTokens.semanticColors.success
    state == MockPaletteState.MARKED -> CadrePrepThemeTokens.semanticColors.warning
    state == MockPaletteState.ANSWERED_AND_MARKED -> MaterialTheme.colorScheme.onSecondaryContainer
    isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
    else -> MaterialTheme.colorScheme.onSurfaceVariant
}

@Composable
private fun paletteBorderColor(state: MockPaletteState, isCurrent: Boolean) = when {
    isCurrent -> MaterialTheme.colorScheme.primary
    state == MockPaletteState.ANSWERED -> CadrePrepThemeTokens.semanticColors.success
    state == MockPaletteState.MARKED -> CadrePrepThemeTokens.semanticColors.warning
    state == MockPaletteState.ANSWERED_AND_MARKED -> MaterialTheme.colorScheme.secondary
    else -> MaterialTheme.colorScheme.outlineVariant
}
