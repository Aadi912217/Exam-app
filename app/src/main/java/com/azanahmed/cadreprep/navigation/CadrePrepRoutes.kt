package com.azanahmed.cadreprep.navigation

import kotlinx.serialization.Serializable

sealed interface CadrePrepRoute

@Serializable
data object OnboardingRoute : CadrePrepRoute

@Serializable
data object HomeRoute : CadrePrepRoute

@Serializable
data object ExamsRoute : CadrePrepRoute

@Serializable
data class AuthorityDetailRoute(val authorityId: String) : CadrePrepRoute

@Serializable
data class ExamProfileDetailRoute(val profileId: String) : CadrePrepRoute

@Serializable
data object PracticeRoute : CadrePrepRoute

@Serializable
data class PracticeSetupRoute(
    val modeName: String,
    val subjectId: String? = null,
    val topicId: String? = null,
    val examProfileId: String? = null,
) : CadrePrepRoute

@Serializable
data class PracticeRunnerRoute(val sessionId: String) : CadrePrepRoute

@Serializable
data class PracticeResultRoute(val sessionId: String) : CadrePrepRoute

@Serializable
data object BookmarksRoute : CadrePrepRoute

@Serializable
data object PracticeHistoryRoute : CadrePrepRoute

@Serializable
data object MocksRoute : CadrePrepRoute

@Serializable
data class CustomMockSetupRoute(
    val authorityId: String? = null,
    val examId: String? = null,
) : CadrePrepRoute

@Serializable
data class MockBriefingRoute(
    val blueprintId: String,
) : CadrePrepRoute

@Serializable
data class MockRunnerRoute(
    val attemptId: String,
) : CadrePrepRoute

@Serializable
data class MockResultRoute(
    val attemptId: String,
) : CadrePrepRoute

@Serializable
data class MockReviewRoute(
    val attemptId: String,
) : CadrePrepRoute

@Serializable
data object MockHistoryRoute : CadrePrepRoute

@Serializable
data object ProgressRoute : CadrePrepRoute

@Serializable
data class MistakesHubRoute(
    val subjectId: String? = null,
    val topicId: String? = null,
) : CadrePrepRoute

@Serializable
data class SubjectAnalyticsRoute(
    val subjectId: String,
) : CadrePrepRoute

@Serializable
data object DailyChallengeRoute : CadrePrepRoute

@Serializable
data object SettingsRoute : CadrePrepRoute

@Serializable
data object AccountRoute : CadrePrepRoute

@Serializable
data object ContentPacksRoute : CadrePrepRoute

@Serializable
data object AiHubRoute : CadrePrepRoute

@Serializable
data class AiStudyPlanRoute(
    val focusSubjectId: String? = null,
) : CadrePrepRoute

@Serializable
data class AiStudyMaterialRoute(
    val subjectId: String? = null,
    val topicId: String? = null,
) : CadrePrepRoute

@Serializable
data object MembershipRoute : CadrePrepRoute
