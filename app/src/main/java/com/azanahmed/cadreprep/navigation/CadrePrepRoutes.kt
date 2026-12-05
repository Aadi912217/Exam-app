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
data object MocksRoute : CadrePrepRoute

@Serializable
data object ProgressRoute : CadrePrepRoute

@Serializable
data object SettingsRoute : CadrePrepRoute
