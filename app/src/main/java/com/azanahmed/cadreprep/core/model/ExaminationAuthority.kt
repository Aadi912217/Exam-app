package com.azanahmed.cadreprep.core.model

data class OfficialSourceReference(
    val label: String,
    val url: String,
    val description: String,
)

data class ExaminationAuthority(
    val id: String,
    val shortName: String,
    val fullName: String,
    val category: ExamCategory,
    val classificationLabel: String,
    val isOfficialCommission: Boolean,
    val summary: String,
    val officialSources: List<OfficialSourceReference>,
    val verificationNotice: String,
)
