package com.azanahmed.cadreprep.core.model

data class Subject(
    val id: String,
    val name: String,
    val description: String,
    val displayOrder: Int,
    val supportsTemporalExpiry: Boolean = false,
    val active: Boolean = true,
)

data class Topic(
    val id: String,
    val subjectId: String,
    val name: String,
    val description: String,
    val displayOrder: Int,
    val active: Boolean = true,
)

data class ExamConfiguration(
    val configId: String,
    val examId: String,
    val durationMinutes: Int,
    val totalQuestions: Int,
    val marksPerCorrect: Double,
    val negativeMarkingEnabled: Boolean,
    val negativeMarksPerWrong: Double,
    val passingPercentage: Double? = null,
    val officialSourceUrl: String,
    val lastVerifiedAtEpochMs: Long,
)
