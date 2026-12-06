package com.azanahmed.cadreprep.feature.analytics.domain

import com.azanahmed.cadreprep.core.common.KarachiTime
import com.azanahmed.cadreprep.core.database.dao.DailyTrendTuple
import com.azanahmed.cadreprep.core.database.dao.ProgressSummaryTuple
import com.azanahmed.cadreprep.core.database.dao.SourceComparisonTuple
import com.azanahmed.cadreprep.core.database.dao.SubjectAggregationTuple
import com.azanahmed.cadreprep.core.database.dao.SubjectPracticeCountTuple
import com.azanahmed.cadreprep.core.database.dao.TopicAggregationTuple
import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.DailyChallengeStatus
import com.azanahmed.cadreprep.core.model.Phase4Constants
import kotlin.math.roundToLong

class DetectWeakTopicsUseCase {
    operator fun invoke(
        ninetyDayTopics: List<TopicAnalytics>,
        activeMistakeCountByTopic: Map<String, Int> = emptyMap(),
    ): WeakTopicEvaluationResult {
        val insufficientCount = ninetyDayTopics.count { topic ->
            topic.totalEvents > 0 && !topic.meetsWeakTopicEvidenceThreshold
        }

        val weakTopics = ninetyDayTopics
            .filter { it.isWeak }
            .map { topic ->
                WeakTopicItem(
                    topicId = topic.topicId,
                    subjectId = topic.subjectId,
                    subjectName = topic.subjectName,
                    topicName = topic.topicName,
                    totalEvents = topic.totalEvents,
                    distinctQuestions = topic.distinctQuestions,
                    wrongCount = topic.wrongCount,
                    accuracyPercent = topic.accuracyPercent,
                    activeMistakeCount = activeMistakeCountByTopic[topic.topicId] ?: 0,
                )
            }
            .sortedWith(
                compareBy<WeakTopicItem> { it.accuracyPercent }
                    .thenByDescending { it.wrongCount }
                    .thenBy { it.topicName },
            )

        return WeakTopicEvaluationResult(
            weakTopics = weakTopics,
            insufficientEvidenceTopicCount = insufficientCount,
        )
    }
}

class CalculateAnalyticsOverviewUseCase {
    operator fun invoke(
        timeRange: AnalyticsTimeRange,
        nowEpochMs: Long,
        summary: ProgressSummaryTuple,
        practiceStudyTimeMs: Long,
        mockStudyTimeMs: Long,
        activeMistakesCount: Int,
        masteredMistakesCount: Int,
        subjects: List<SubjectAggregationTuple>,
        dailyTrends: List<DailyTrendTuple>,
        sourceTuples: List<SourceComparisonTuple>,
        weakTopicResult: WeakTopicEvaluationResult,
    ): AnalyticsOverview {
        val answered = summary.totalEvents
        val accuracy = if (answered <= 0) 0.0 else (summary.correctCount * 100.0) / answered
        val totalStudyTimeMs = practiceStudyTimeMs.coerceAtLeast(0L) + mockStudyTimeMs.coerceAtLeast(0L)

        val subjectAnalytics = subjects.map { tuple ->
            val subjAccuracy = if (tuple.totalEvents <= 0) 0.0 else (tuple.correctCount * 100.0) / tuple.totalEvents
            SubjectAnalytics(
                subjectId = tuple.subjectId,
                subjectName = tuple.subjectName,
                displayOrder = tuple.displayOrder,
                totalEvents = tuple.totalEvents,
                distinctQuestions = tuple.distinctQuestions,
                correctCount = tuple.correctCount,
                wrongCount = tuple.wrongCount,
                accuracyPercent = subjAccuracy,
                avgAnsweringDurationMs = if (tuple.totalEvents <= 0) 0L else tuple.avgAnsweringDurationMs.roundToLong(),
                lastAttemptedAtEpochMs = tuple.lastAttemptedAtEpochMs,
            )
        }

        val dailyPoints = buildDailyChartPoints(
            timeRange = timeRange,
            nowEpochMs = nowEpochMs,
            trends = dailyTrends,
        )

        val tupleBySource = sourceTuples.associateBy { it.sourceType }
        val comparisons = AttemptSourceType.entries.map { source ->
            val row = tupleBySource[source]
            val total = row?.totalEvents ?: 0
            val correct = row?.correctCount ?: 0
            SourceComparisonItem(
                sourceType = source,
                totalEvents = total,
                correctCount = correct,
                accuracyPercent = if (total <= 0) 0.0 else (correct * 100.0) / total,
                avgAnsweringDurationMs = if (total <= 0) 0L else (row?.avgAnsweringDurationMs ?: 0.0).roundToLong(),
            )
        }

        return AnalyticsOverview(
            timeRange = timeRange,
            totalAnsweredEvents = answered,
            distinctQuestionsAttempted = summary.distinctQuestions,
            correctCount = summary.correctCount,
            wrongCount = summary.wrongCount,
            accuracyPercent = accuracy,
            avgAnsweringDurationMs = if (answered <= 0) 0L else summary.avgAnsweringDurationMs.roundToLong(),
            totalStudyTimeMs = totalStudyTimeMs,
            activeMistakesCount = activeMistakesCount,
            masteredMistakesCount = masteredMistakesCount,
            dailyPoints = dailyPoints,
            subjectStats = subjectAnalytics,
            weakTopics = weakTopicResult.weakTopics,
            insufficientEvidenceTopicCount = weakTopicResult.insufficientEvidenceTopicCount,
            sourceComparisons = comparisons,
        )
    }

    private fun buildDailyChartPoints(
        timeRange: AnalyticsTimeRange,
        nowEpochMs: Long,
        trends: List<DailyTrendTuple>,
    ): List<DailyChartPoint> {
        val byDate = trends.associateBy { it.karachiDateKey }
        val dateKeys: List<String> = when (timeRange) {
            AnalyticsTimeRange.SEVEN_DAYS -> KarachiTime.recentDateKeys(nowEpochMs, 7)
            AnalyticsTimeRange.THIRTY_DAYS,
            AnalyticsTimeRange.NINETY_DAYS,
            -> {
                if (byDate.isEmpty()) {
                    emptyList()
                } else {
                    KarachiTime.recentDateKeys(nowEpochMs, 14)
                }
            }
            AnalyticsTimeRange.ALL_TIME -> trends.takeLast(14).map { it.karachiDateKey }
        }

        return dateKeys.map { dateKey ->
            val row = byDate[dateKey]
            val count = row?.totalEvents ?: 0
            val correct = row?.correctCount ?: 0
            val wrong = row?.wrongCount ?: 0
            DailyChartPoint(
                karachiDateKey = dateKey,
                shortLabel = KarachiTime.shortLabelForDateKey(dateKey),
                answeredCount = count,
                correctCount = correct,
                wrongCount = wrong,
                accuracyPercent = if (count <= 0) null else (correct * 100.0) / count,
            )
        }
    }
}

fun TopicAggregationTuple.toDomain(): TopicAnalytics {
    val accuracy = if (totalEvents <= 0) 0.0 else (correctCount * 100.0) / totalEvents
    return TopicAnalytics(
        topicId = topicId,
        subjectId = subjectId,
        subjectName = subjectName,
        topicName = topicName,
        displayOrder = displayOrder,
        totalEvents = totalEvents,
        distinctQuestions = distinctQuestions,
        correctCount = correctCount,
        wrongCount = wrongCount,
        accuracyPercent = accuracy,
        avgAnsweringDurationMs = if (totalEvents <= 0) 0L else avgAnsweringDurationMs.roundToLong(),
        lastAttemptedAtEpochMs = lastAttemptedAtEpochMs,
    )
}

class RecommendPracticeUseCase {
    operator fun invoke(
        activeMistakesCount: Int,
        weakTopics: List<WeakTopicItem>,
        todayChallengeStatus: DailyChallengeStatus?,
        todayChallengeQuestionCount: Int,
        subjectCoverage: List<SubjectPracticeCountTuple>,
    ): RecommendedPractice? {
        if (activeMistakesCount > 0) {
            return RecommendedPractice(
                type = RecommendationType.MISTAKES_REVISION,
                title = "Revise Missed Questions",
                subtitle = "$activeMistakesCount question(s) need ${Phase4Constants.MISTAKE_MASTERY_CONSECUTIVE_CORRECT} consecutive correct revision answers.",
                actionLabel = "Open Mistakes",
            )
        }

        val weakestTopic = weakTopics.firstOrNull()
        if (weakestTopic != null) {
            return RecommendedPractice(
                type = RecommendationType.WEAK_TOPIC,
                title = "Strengthen ${weakestTopic.topicName}",
                subtitle = "${weakestTopic.subjectName} • ${weakestTopic.accuracyPercent.toInt()}% accuracy across ${weakestTopic.totalEvents} answers",
                actionLabel = "Practice Topic",
                subjectId = weakestTopic.subjectId,
                topicId = weakestTopic.topicId,
            )
        }

        if (todayChallengeStatus != null &&
            todayChallengeStatus != DailyChallengeStatus.COMPLETED &&
            todayChallengeQuestionCount >= Phase4Constants.DAILY_CHALLENGE_QUESTION_COUNT
        ) {
            return RecommendedPractice(
                type = RecommendationType.DAILY_CHALLENGE,
                title = "Complete Today's Daily Challenge",
                subtitle = "$todayChallengeQuestionCount mixed MCQs ready for your PKT study streak.",
                actionLabel = if (todayChallengeStatus == DailyChallengeStatus.IN_PROGRESS) {
                    "Continue Challenge"
                } else {
                    "Start Challenge"
                },
            )
        }

        val eligibleSubjects = subjectCoverage.filter { it.eligibleQuestionCount > 0 }
        val leastPracticed = eligibleSubjects.minWithOrNull(
            compareBy<SubjectPracticeCountTuple> { it.attemptedDistinctCount }
                .thenByDescending { it.eligibleQuestionCount },
        ) ?: return null

        return RecommendedPractice(
            type = RecommendationType.LEAST_PRACTICED_SUBJECT,
            title = "Practice ${leastPracticed.subjectName}",
            subtitle = if (leastPracticed.attemptedDistinctCount == 0) {
                "${leastPracticed.eligibleQuestionCount} offline questions ready to begin"
            } else {
                "${leastPracticed.attemptedDistinctCount} of ${leastPracticed.eligibleQuestionCount} questions attempted"
            },
            actionLabel = "Start Subject Drill",
            subjectId = leastPracticed.subjectId,
        )
    }
}
