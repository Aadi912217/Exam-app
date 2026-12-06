package com.azanahmed.cadreprep.feature.analytics.domain

import com.azanahmed.cadreprep.core.model.AnalyticsTimeRange
import com.azanahmed.cadreprep.core.model.AttemptSourceType
import com.azanahmed.cadreprep.core.model.Phase4Constants

data class AnalyticsOverview(
    val timeRange: AnalyticsTimeRange = AnalyticsTimeRange.THIRTY_DAYS,
    val totalAnsweredEvents: Int = 0,
    val distinctQuestionsAttempted: Int = 0,
    val correctCount: Int = 0,
    val wrongCount: Int = 0,
    val accuracyPercent: Double = 0.0,
    val avgAnsweringDurationMs: Long = 0L,
    val totalStudyTimeMs: Long = 0L,
    val activeMistakesCount: Int = 0,
    val masteredMistakesCount: Int = 0,
    val dailyPoints: List<DailyChartPoint> = emptyList(),
    val subjectStats: List<SubjectAnalytics> = emptyList(),
    val weakTopics: List<WeakTopicItem> = emptyList(),
    val insufficientEvidenceTopicCount: Int = 0,
    val sourceComparisons: List<SourceComparisonItem> = emptyList(),
) {
    val hasAnyActivity: Boolean
        get() = totalAnsweredEvents > 0 || totalStudyTimeMs > 0L
}

data class DailyChartPoint(
    val karachiDateKey: String,
    val shortLabel: String,
    val answeredCount: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Double?,
)

data class SubjectAnalytics(
    val subjectId: String,
    val subjectName: String,
    val displayOrder: Int,
    val totalEvents: Int,
    val distinctQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Double,
    val avgAnsweringDurationMs: Long,
    val lastAttemptedAtEpochMs: Long?,
)

data class TopicAnalytics(
    val topicId: String,
    val subjectId: String,
    val subjectName: String,
    val topicName: String,
    val displayOrder: Int,
    val totalEvents: Int,
    val distinctQuestions: Int,
    val correctCount: Int,
    val wrongCount: Int,
    val accuracyPercent: Double,
    val avgAnsweringDurationMs: Long,
    val lastAttemptedAtEpochMs: Long?,
) {
    val meetsWeakTopicEvidenceThreshold: Boolean
        get() = distinctQuestions >= Phase4Constants.WEAK_TOPIC_MIN_DISTINCT_QUESTIONS &&
            totalEvents >= Phase4Constants.WEAK_TOPIC_MIN_EVENTS

    val isWeak: Boolean
        get() = meetsWeakTopicEvidenceThreshold &&
            accuracyPercent < Phase4Constants.WEAK_TOPIC_ACCURACY_THRESHOLD_PERCENT
}

data class WeakTopicItem(
    val topicId: String,
    val subjectId: String,
    val subjectName: String,
    val topicName: String,
    val totalEvents: Int,
    val distinctQuestions: Int,
    val wrongCount: Int,
    val accuracyPercent: Double,
    val activeMistakeCount: Int,
)

data class WeakTopicEvaluationResult(
    val weakTopics: List<WeakTopicItem>,
    val insufficientEvidenceTopicCount: Int,
)

data class SourceComparisonItem(
    val sourceType: AttemptSourceType,
    val totalEvents: Int,
    val correctCount: Int,
    val accuracyPercent: Double,
    val avgAnsweringDurationMs: Long,
)

data class SubjectAnalyticsDetail(
    val subject: SubjectAnalytics,
    val timeRange: AnalyticsTimeRange,
    val topics: List<TopicAnalytics>,
    val weakTopicIds: Set<String>,
)

data class HomeProgressSummary(
    val totalAnsweredEvents: Int = 0,
    val accuracyPercent: Double = 0.0,
    val totalStudyTimeMs: Long = 0L,
    val activeMistakesCount: Int = 0,
    val masteredCount: Int = 0,
) {
    val hasActivity: Boolean
        get() = totalAnsweredEvents > 0 || totalStudyTimeMs > 0L
}

enum class RecommendationType {
    MISTAKES_REVISION,
    WEAK_TOPIC,
    DAILY_CHALLENGE,
    LEAST_PRACTICED_SUBJECT,
}

data class RecommendedPractice(
    val type: RecommendationType,
    val title: String,
    val subtitle: String,
    val actionLabel: String,
    val subjectId: String? = null,
    val topicId: String? = null,
)
