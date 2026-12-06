package com.azanahmed.cadreprep.core.model

enum class AttemptSourceType(val label: String) {
    PRACTICE("Practice"),
    MOCK("Mock Exam"),
    DAILY_CHALLENGE("Daily Challenge"),
}

enum class DailyChallengeStatus(val label: String) {
    NOT_STARTED("Not Started"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed"),
}

enum class AnalyticsTimeRange(
    val label: String,
    val windowDays: Int?,
) {
    SEVEN_DAYS("7D", 7),
    THIRTY_DAYS("30D", 30),
    NINETY_DAYS("90D", 90),
    ALL_TIME("All Time", null),
}

enum class MistakeFilterStatus(val label: String) {
    NEEDS_REVISION("Needs Revision"),
    MASTERED("Mastered"),
    ALL("All Missed"),
}

enum class MistakeSortOrder(val label: String) {
    MOST_RECENT("Most Recent"),
    FREQUENTLY_MISSED("Frequently Missed"),
}

object Phase4Constants {
    const val MISTAKE_MASTERY_CONSECUTIVE_CORRECT = 2
    const val WEAK_TOPIC_WINDOW_DAYS = 90
    const val WEAK_TOPIC_MIN_DISTINCT_QUESTIONS = 5
    const val WEAK_TOPIC_MIN_EVENTS = 8
    const val WEAK_TOPIC_ACCURACY_THRESHOLD_PERCENT = 60.0
    const val DAILY_CHALLENGE_QUESTION_COUNT = 10
    const val DAILY_CHALLENGE_RECENT_LOOKBACK_DAYS = 14
}
