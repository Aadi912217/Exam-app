package com.azanahmed.cadreprep.core.model

enum class ExamCategory(
    val displayName: String,
    val shortLabel: String,
    val description: String,
) {
    FEDERAL(
        displayName = "Federal",
        shortLabel = "Federal",
        description = "Federal civil service and federal ministry general recruitment across Pakistan.",
    ),
    PUNJAB(
        displayName = "Punjab",
        shortLabel = "Punjab",
        description = "Punjab provincial recruitment and departmental screening examinations.",
    ),
    TESTING_AGENCIES(
        displayName = "Testing Agencies",
        shortLabel = "Agencies",
        description = "Standardized aptitude, screening, and recruitment assessments across institutions.",
    ),
    KHYBER_PAKHTUNKHWA(
        displayName = "Khyber Pakhtunkhwa",
        shortLabel = "KP",
        description = "Khyber Pakhtunkhwa provincial public service and regional screening pathways.",
    ),
    GILGIT_BALTISTAN(
        displayName = "Gilgit-Baltistan",
        shortLabel = "GB",
        description = "Regional recruitment preparation category for Gilgit-Baltistan candidates.",
    ),
}
