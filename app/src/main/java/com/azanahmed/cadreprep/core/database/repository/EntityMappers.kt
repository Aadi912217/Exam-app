package com.azanahmed.cadreprep.core.database.repository

import com.azanahmed.cadreprep.core.database.entity.AuthorityWithSources
import com.azanahmed.cadreprep.core.database.entity.BookmarkWithQuestion
import com.azanahmed.cadreprep.core.database.entity.ExamConfigurationEntity
import com.azanahmed.cadreprep.core.database.entity.ExamWithFocusAreas
import com.azanahmed.cadreprep.core.database.entity.PracticeAnswerEntity
import com.azanahmed.cadreprep.core.database.entity.PracticeSessionWithRelations
import com.azanahmed.cadreprep.core.database.entity.QuestionOptionEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionReportEntity
import com.azanahmed.cadreprep.core.database.entity.QuestionWithRelations
import com.azanahmed.cadreprep.core.database.entity.SubjectEntity
import com.azanahmed.cadreprep.core.database.entity.TopicEntity
import com.azanahmed.cadreprep.core.model.BookmarkEntry
import com.azanahmed.cadreprep.core.model.ExamConfiguration
import com.azanahmed.cadreprep.core.model.ExamProfileSummary
import com.azanahmed.cadreprep.core.model.ExaminationAuthority
import com.azanahmed.cadreprep.core.model.OfficialSourceReference
import com.azanahmed.cadreprep.core.model.PracticeAnswer
import com.azanahmed.cadreprep.core.model.PracticeSession
import com.azanahmed.cadreprep.core.model.Question
import com.azanahmed.cadreprep.core.model.QuestionExamMapping
import com.azanahmed.cadreprep.core.model.QuestionOption
import com.azanahmed.cadreprep.core.model.QuestionReport
import com.azanahmed.cadreprep.core.model.Subject
import com.azanahmed.cadreprep.core.model.Topic

fun AuthorityWithSources.toDomain(): ExaminationAuthority = ExaminationAuthority(
    id = authority.id,
    shortName = authority.shortName,
    fullName = authority.fullName,
    category = authority.category,
    classificationLabel = authority.classificationLabel,
    isOfficialCommission = authority.isOfficialCommission,
    summary = authority.summary,
    officialSources = sources
        .sortedBy { it.orderIndex }
        .map { source ->
            OfficialSourceReference(
                label = source.label,
                url = source.url,
                description = source.description,
            )
        },
    verificationNotice = authority.verificationNotice,
)

fun ExamWithFocusAreas.toDomain(): ExamProfileSummary = ExamProfileSummary(
    id = exam.id,
    authorityId = exam.authorityId,
    title = exam.title,
    categoryTag = exam.categoryTag,
    targetCandidates = exam.targetCandidates,
    description = exam.description,
    preparationFocusAreas = focusAreas
        .sortedBy { it.orderIndex }
        .map { it.focusArea },
    patternVerificationStatus = exam.patternVerificationStatus,
    officialSourceUrl = exam.officialSourceUrl,
)

fun SubjectEntity.toDomain(): Subject = Subject(
    id = subjectId,
    name = name,
    description = description,
    displayOrder = displayOrder,
    supportsTemporalExpiry = supportsTemporalExpiry,
    active = active,
)

fun TopicEntity.toDomain(): Topic = Topic(
    id = topicId,
    subjectId = subjectId,
    name = name,
    description = description,
    displayOrder = displayOrder,
    active = active,
)

fun ExamConfigurationEntity.toDomain(): ExamConfiguration = ExamConfiguration(
    configId = configId,
    examId = examId,
    durationMinutes = durationMinutes,
    totalQuestions = totalQuestions,
    marksPerCorrect = marksPerCorrect,
    negativeMarkingEnabled = negativeMarkingEnabled,
    negativeMarksPerWrong = negativeMarksPerWrong,
    passingPercentage = passingPercentage,
    officialSourceUrl = officialSourceUrl,
    lastVerifiedAtEpochMs = lastVerifiedAtEpochMs,
)

fun QuestionOptionEntity.toDomain(): QuestionOption = QuestionOption(
    optionId = optionId,
    questionId = questionId,
    label = label,
    text = text,
    orderIndex = orderIndex,
)

fun QuestionWithRelations.toDomain(): Question = Question(
    questionId = question.questionId,
    statement = question.statement,
    options = options.sortedBy { it.orderIndex }.map { it.toDomain() },
    correctOptionId = question.correctOptionId,
    explanation = question.explanation,
    distractorExplanation = question.distractorExplanation,
    subjectId = question.subjectId,
    subjectName = subject?.name.orEmpty(),
    topicId = question.topicId,
    topicName = topic?.name.orEmpty(),
    difficulty = question.difficulty,
    language = question.language,
    associatedExamMappings = examLinks.map { link ->
        QuestionExamMapping(
            questionId = link.questionId,
            examId = link.examId,
            mappingType = link.mappingType,
            sourceReference = link.sourceReference,
        )
    },
    sourceReference = question.sourceReference,
    sourceTitle = question.sourceTitle,
    sourceLocation = question.sourceLocation,
    verificationStatus = question.verificationStatus,
    publicationStatus = question.publicationStatus,
    contentVersion = question.contentVersion,
    createdAtEpochMs = question.createdAtEpochMs,
    lastVerifiedAtEpochMs = question.lastVerifiedAtEpochMs,
    effectiveDateEpochMs = question.effectiveDateEpochMs,
    publishedAtEpochMs = question.publishedAtEpochMs,
    reviewDueAtEpochMs = question.reviewDueAtEpochMs,
    packId = question.packId,
    normalizedStemHash = question.normalizedStemHash,
)

fun PracticeAnswerEntity.toDomain(): PracticeAnswer = PracticeAnswer(
    sessionId = sessionId,
    questionId = questionId,
    selectedOptionId = selectedOptionId,
    isCorrect = isCorrect,
    answeringDurationMs = answeringDurationMs,
    answeredAtEpochMs = answeredAtEpochMs,
)

fun PracticeSessionWithRelations.toDomain(): PracticeSession = PracticeSession(
    sessionId = session.sessionId,
    practiceMode = session.practiceMode,
    feedbackMode = session.feedbackMode,
    title = session.title,
    filterSubjectIds = subjectFilters.map { it.subjectId }.sorted(),
    filterTopicId = session.filterTopicId,
    filterExamId = session.filterExamId,
    difficultyFilter = session.difficultyFilter,
    attemptFilter = session.attemptFilter,
    orderedQuestionIds = sessionQuestions.sortedBy { it.orderIndex }.map { it.questionId },
    currentQuestionIndex = session.currentQuestionIndex,
    status = session.status,
    totalQuestions = session.totalQuestions,
    correctCount = session.correctCount,
    wrongCount = session.wrongCount,
    unansweredCount = session.unansweredCount,
    startedAtEpochMs = session.startedAtEpochMs,
    completedAtEpochMs = session.completedAtEpochMs,
    accumulatedTimeMs = session.accumulatedTimeMs,
    lastActiveAtEpochMs = session.lastActiveAtEpochMs,
    challengeDateKey = session.challengeDateKey,
)

fun BookmarkWithQuestion.toDomain(): BookmarkEntry? {
    val details = questionDetails ?: return null
    return BookmarkEntry(
        questionId = bookmark.questionId,
        createdAtEpochMs = bookmark.createdAtEpochMs,
        question = details.toDomain(),
    )
}

fun QuestionReportEntity.toDomain(): QuestionReport = QuestionReport(
    reportId = reportId,
    questionId = questionId,
    contentVersion = contentVersion,
    reportType = reportType,
    details = details,
    createdAtEpochMs = createdAtEpochMs,
    localStatus = localStatus,
)
