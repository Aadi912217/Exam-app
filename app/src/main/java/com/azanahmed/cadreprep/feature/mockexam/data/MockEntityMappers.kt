package com.azanahmed.cadreprep.feature.mockexam.data

import com.azanahmed.cadreprep.core.database.entity.MockAttemptAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptSectionEntity
import com.azanahmed.cadreprep.core.database.entity.MockAttemptWithRelations
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintSourceEntity
import com.azanahmed.cadreprep.core.database.entity.MockBlueprintWithRelations
import com.azanahmed.cadreprep.core.database.entity.MockExamAttemptEntity
import com.azanahmed.cadreprep.core.database.entity.MockSectionEntity
import com.azanahmed.cadreprep.core.model.Difficulty
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptAnswer
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAttemptSection
import com.azanahmed.cadreprep.feature.mockexam.domain.MockAuthoritativeSource
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamAttempt
import com.azanahmed.cadreprep.feature.mockexam.domain.MockExamBlueprint
import com.azanahmed.cadreprep.feature.mockexam.domain.MockQuestionConstraint
import com.azanahmed.cadreprep.feature.mockexam.domain.MockSectionBlueprint
import java.math.BigDecimal

internal fun String?.toBigDecimalOrNullSafe(): BigDecimal? =
    this?.trim()?.takeIf { it.isNotEmpty() }?.let { runCatching { BigDecimal(it) }.getOrNull() }

internal fun String.toBigDecimalOrZero(): BigDecimal =
    toBigDecimalOrNullSafe() ?: BigDecimal.ZERO

fun MockBlueprintSourceEntity.toDomain(): MockAuthoritativeSource = MockAuthoritativeSource(
    sourceId = sourceId,
    sourceTitle = sourceTitle,
    issuingAuthority = issuingAuthority,
    officialUrl = officialUrl,
    documentSection = documentSection,
    verificationDateEpochMs = verificationDateEpochMs,
    applicableExamNote = applicableExamNote,
)

fun MockSectionEntity.toDomain(): MockSectionBlueprint = MockSectionBlueprint(
    sectionId = sectionId,
    orderIndex = orderIndex,
    title = title,
    questionCount = questionCount,
    positiveMarks = positiveMarks.toBigDecimalOrZero(),
    negativeMarks = negativeMarks.toBigDecimalOrZero(),
    unattemptedMarks = unattemptedMarks.toBigDecimalOrZero(),
    sectionDurationSeconds = sectionDurationSeconds,
    constraint = MockQuestionConstraint(
        subjectIds = filterSubjectIdsCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet(),
        topicId = filterTopicId,
        difficulty = filterDifficulty?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() },
        examId = filterExamId,
    ),
)

fun MockBlueprintWithRelations.toDomain(): MockExamBlueprint = MockExamBlueprint(
    blueprintId = blueprint.blueprintId,
    examId = blueprint.examId,
    authorityId = blueprint.authorityId,
    title = blueprint.title,
    description = blueprint.description,
    blueprintType = blueprint.blueprintType,
    verificationStatus = blueprint.verificationStatus,
    publicationStatus = blueprint.publicationStatus,
    durationSeconds = blueprint.durationSeconds,
    totalQuestions = blueprint.totalQuestions,
    defaultPositiveMarks = blueprint.defaultPositiveMarks.toBigDecimalOrZero(),
    defaultNegativeMarks = blueprint.defaultNegativeMarks.toBigDecimalOrZero(),
    unattemptedMarks = blueprint.unattemptedMarks.toBigDecimalOrZero(),
    passingPercentage = blueprint.passingPercentage.toBigDecimalOrNullSafe(),
    allowPauseExit = blueprint.allowPauseExit,
    allowSectionJumping = blueprint.allowSectionJumping,
    sectionLocked = blueprint.sectionLocked,
    shuffleQuestions = blueprint.shuffleQuestions,
    instructionsText = blueprint.instructionsText,
    contentVersion = blueprint.contentVersion,
    sources = sources.map { it.toDomain() },
    sections = sections.sortedBy { it.orderIndex }.map { it.toDomain() },
    createdAtEpochMs = blueprint.createdAtEpochMs,
    updatedAtEpochMs = blueprint.updatedAtEpochMs,
)

fun MockExamAttemptEntity.toDomain(): MockExamAttempt = MockExamAttempt(
    attemptId = attemptId,
    blueprintId = blueprintId,
    blueprintType = blueprintType,
    verificationStatus = verificationStatus,
    examId = examId,
    authorityId = authorityId,
    title = titleSnapshot,
    durationSeconds = durationSecondsSnapshot,
    totalQuestions = totalQuestionsSnapshot,
    defaultPositiveMarks = positiveMarksSnapshot.toBigDecimalOrZero(),
    defaultNegativeMarks = negativeMarksSnapshot.toBigDecimalOrZero(),
    unattemptedMarks = unattemptedMarksSnapshot.toBigDecimalOrZero(),
    passingPercentage = passingPercentageSnapshot.toBigDecimalOrNullSafe(),
    allowPauseExit = allowPauseExitSnapshot,
    sectionLocked = sectionLockedSnapshot,
    authoritativeSourceSummary = authoritativeSourceSummarySnapshot,
    status = status,
    currentQuestionIndex = currentQuestionIndex,
    startedAtEpochMs = startedAtEpochMs,
    startedElapsedRealtimeMs = startedElapsedRealtimeMs,
    startedBootCount = startedBootCount,
    deadlineEpochMs = deadlineEpochMs,
    lastKnownRemainingMs = lastKnownRemainingMs,
    lastUpdatedElapsedRealtimeMs = lastUpdatedElapsedRealtimeMs,
    lastUpdatedEpochMs = lastUpdatedEpochMs,
    submittedAtEpochMs = submittedAtEpochMs,
    timeUsedSeconds = timeUsedSeconds,
    clockAnomalyDetected = clockAnomalyDetected,
    clockAnomalyReason = clockAnomalyReason,
    isDevelopmentSimulation = isDevelopmentSimulation,
    rawScore = rawScore.toBigDecimalOrNullSafe(),
    maxScore = maxScore.toBigDecimalOrNullSafe(),
    percentageScore = percentageScore.toBigDecimalOrNullSafe(),
    correctCount = correctCount,
    incorrectCount = incorrectCount,
    unansweredCount = unansweredCount,
    createdAtEpochMs = createdAtEpochMs,
)

fun MockAttemptSectionEntity.toDomain(): MockAttemptSection = MockAttemptSection(
    sectionId = sectionId,
    orderIndex = orderIndex,
    title = title,
    questionCount = questionCount,
    positiveMarks = positiveMarks.toBigDecimalOrZero(),
    negativeMarks = negativeMarks.toBigDecimalOrZero(),
    unattemptedMarks = unattemptedMarks.toBigDecimalOrZero(),
)

fun MockAttemptAnswerEntity.toDomain(): MockAttemptAnswer = MockAttemptAnswer(
    attemptId = attemptId,
    questionId = questionId,
    selectedOptionId = selectedOptionId,
    isMarkedForReview = isMarkedForReview,
    visited = visited,
    answeringDurationMs = answeringDurationMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun MockExamBlueprint.toEntity(): MockBlueprintEntity = MockBlueprintEntity(
    blueprintId = blueprintId,
    examId = examId,
    authorityId = authorityId,
    title = title,
    description = description,
    blueprintType = blueprintType,
    verificationStatus = verificationStatus,
    publicationStatus = publicationStatus,
    durationSeconds = durationSeconds,
    totalQuestions = totalQuestions,
    defaultPositiveMarks = defaultPositiveMarks.toPlainString(),
    defaultNegativeMarks = defaultNegativeMarks.toPlainString(),
    unattemptedMarks = unattemptedMarks.toPlainString(),
    passingPercentage = passingPercentage?.toPlainString(),
    allowPauseExit = allowPauseExit,
    allowSectionJumping = allowSectionJumping,
    sectionLocked = sectionLocked,
    shuffleQuestions = shuffleQuestions,
    instructionsText = instructionsText,
    contentVersion = contentVersion,
    createdAtEpochMs = createdAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
)

fun MockAuthoritativeSource.toEntity(blueprintId: String): MockBlueprintSourceEntity =
    MockBlueprintSourceEntity(
        sourceId = sourceId,
        blueprintId = blueprintId,
        sourceTitle = sourceTitle,
        issuingAuthority = issuingAuthority,
        officialUrl = officialUrl,
        documentSection = documentSection,
        verificationDateEpochMs = verificationDateEpochMs,
        applicableExamNote = applicableExamNote,
    )

fun MockSectionBlueprint.toEntity(blueprintId: String): MockSectionEntity = MockSectionEntity(
    sectionId = sectionId,
    blueprintId = blueprintId,
    orderIndex = orderIndex,
    title = title,
    questionCount = questionCount,
    positiveMarks = positiveMarks.toPlainString(),
    negativeMarks = negativeMarks.toPlainString(),
    unattemptedMarks = unattemptedMarks.toPlainString(),
    sectionDurationSeconds = sectionDurationSeconds,
    filterSubjectIdsCsv = constraint.subjectIds.sorted().joinToString(","),
    filterTopicId = constraint.topicId,
    filterDifficulty = constraint.difficulty?.name,
    filterExamId = constraint.examId,
)
