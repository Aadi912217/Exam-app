package com.azanahmed.cadreprep.feature.directory

import com.azanahmed.cadreprep.core.model.ExamCategory
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority

data class DirectoryUiState(
    val isLoading: Boolean = true,
    val searchQuery: String = "",
    val selectedCategory: ExamCategory? = null,
    val authorities: List<ExaminationAuthority> = emptyList(),
    val preparationProfiles: List<ExamProfileSummary> = emptyList(),
    val pinnedAuthorityIds: Set<String> = emptySet(),
)
