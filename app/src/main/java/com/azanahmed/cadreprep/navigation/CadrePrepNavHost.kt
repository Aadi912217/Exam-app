package com.azanahmed.cadreprep.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.core.model.OwnerScope
import com.azanahmed.cadreprep.core.model.PracticeMode
import com.azanahmed.cadreprep.core.model.UserPreferences
import com.azanahmed.cadreprep.feature.account.presentation.AccountViewModel
import com.azanahmed.cadreprep.feature.account.ui.AccountScreen
import com.azanahmed.cadreprep.feature.ai.domain.AiQuestionContext
import com.azanahmed.cadreprep.feature.ai.domain.StudyPlanActionType
import com.azanahmed.cadreprep.feature.ai.presentation.AiQuestionTutorViewModel
import com.azanahmed.cadreprep.feature.ai.presentation.AiStudyMaterialViewModel
import com.azanahmed.cadreprep.feature.ai.presentation.AiStudyPlanViewModel
import com.azanahmed.cadreprep.feature.ai.presentation.AiTutorHubViewModel
import com.azanahmed.cadreprep.feature.ai.ui.AiStudyMaterialScreen
import com.azanahmed.cadreprep.feature.ai.ui.AiStudyPlanScreen
import com.azanahmed.cadreprep.feature.ai.ui.AiTutorBottomSheet
import com.azanahmed.cadreprep.feature.ai.ui.AiTutorHubScreen
import com.azanahmed.cadreprep.feature.analytics.presentation.AnalyticsOverviewViewModel
import com.azanahmed.cadreprep.feature.analytics.presentation.SubjectAnalyticsViewModel
import com.azanahmed.cadreprep.feature.analytics.ui.AnalyticsOverviewScreen
import com.azanahmed.cadreprep.feature.analytics.ui.SubjectAnalyticsDetailScreen
import com.azanahmed.cadreprep.feature.dailychallenge.presentation.DailyChallengeViewModel
import com.azanahmed.cadreprep.feature.dailychallenge.ui.DailyChallengeScreen
import com.azanahmed.cadreprep.feature.directory.AuthorityDetailScreen
import com.azanahmed.cadreprep.feature.directory.DirectoryScreen
import com.azanahmed.cadreprep.feature.directory.DirectoryViewModel
import com.azanahmed.cadreprep.feature.directory.ExamProfileDetailScreen
import com.azanahmed.cadreprep.feature.home.HomeScreen
import com.azanahmed.cadreprep.feature.home.HomeViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.CustomMockSetupViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockBriefingViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockHistoryViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockHubViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockResultViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockReviewViewModel
import com.azanahmed.cadreprep.feature.mockexam.presentation.MockRunnerViewModel
import com.azanahmed.cadreprep.feature.mockexam.ui.CustomMockSetupScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockBriefingScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockHistoryScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockHubScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockResultScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockReviewScreen
import com.azanahmed.cadreprep.feature.mockexam.ui.MockRunnerScreen
import com.azanahmed.cadreprep.feature.monetization.presentation.MembershipViewModel
import com.azanahmed.cadreprep.feature.monetization.ui.MembershipScreen
import com.azanahmed.cadreprep.feature.onboarding.OnboardingScreen
import com.azanahmed.cadreprep.feature.onboarding.OnboardingViewModel
import com.azanahmed.cadreprep.feature.packs.presentation.ContentPacksViewModel
import com.azanahmed.cadreprep.feature.packs.ui.ContentPacksScreen
import com.azanahmed.cadreprep.feature.practice.BookmarksScreen
import com.azanahmed.cadreprep.feature.practice.BookmarksViewModel
import com.azanahmed.cadreprep.feature.practice.PracticeHistoryScreen
import com.azanahmed.cadreprep.feature.practice.PracticeHistoryViewModel
import com.azanahmed.cadreprep.feature.practice.PracticeHubScreen
import com.azanahmed.cadreprep.feature.practice.PracticeHubViewModel
import com.azanahmed.cadreprep.feature.practice.PracticeResultScreen
import com.azanahmed.cadreprep.feature.practice.PracticeResultViewModel
import com.azanahmed.cadreprep.feature.practice.PracticeRunnerScreen
import com.azanahmed.cadreprep.feature.practice.PracticeRunnerViewModel
import com.azanahmed.cadreprep.feature.practice.PracticeSetupScreen
import com.azanahmed.cadreprep.feature.practice.PracticeSetupViewModel
import com.azanahmed.cadreprep.feature.revision.presentation.MistakesHubViewModel
import com.azanahmed.cadreprep.feature.revision.ui.MistakesHubScreen
import com.azanahmed.cadreprep.feature.settings.SettingsScreen
import com.azanahmed.cadreprep.feature.settings.SettingsViewModel

private val MediumWidthBreakpoint = 600.dp

@Composable
fun CadrePrepAppShell(
    appContainer: AppContainer,
    onboardingCompleted: Boolean,
    modifier: Modifier = Modifier,
    activeOwnerId: String = OwnerScope.GUEST_OWNER_ID,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val userPreferences by appContainer.preferencesRepository.userPreferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val aiTutorEnabled = userPreferences.aiTutorEnabled

    val isTopLevelDestination = TopLevelDestination.entries.any { topLevel ->
        currentDestination?.hierarchy?.any { it.hasRoute(topLevel.route::class) } == true
    }

    val startRoute: CadrePrepRoute = androidx.compose.runtime.remember {
        if (onboardingCompleted) HomeRoute else OnboardingRoute
    }

    val navigateToTopLevel: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = destination.route != startRoute
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= MediumWidthBreakpoint

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevelDestination && !useNavigationRail) {
                    NavigationBar(
                        modifier = Modifier.testTag("bottom_navigation_bar"),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(destination.route::class)
                            } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination) },
                                modifier = Modifier.testTag(destination.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = destination.label,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (isTopLevelDestination && useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .testTag("side_navigation_rail"),
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.safeDrawing,
                    ) {
                        TopLevelDestination.entries.forEach { destination ->
                            val selected = currentDestination?.hierarchy?.any {
                                it.hasRoute(destination.route::class)
                            } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTopLevel(destination) },
                                modifier = Modifier.testTag(destination.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) {
                                            destination.selectedIcon
                                        } else {
                                            destination.unselectedIcon
                                        },
                                        contentDescription = destination.label,
                                    )
                                },
                                label = { Text(destination.label) },
                            )
                        }
                    }
                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }

                Box(modifier = Modifier.weight(1f)) {
                    CadrePrepNavHost(
                        navController = navController,
                        startDestination = startRoute,
                        appContainer = appContainer,
                        aiTutorEnabled = aiTutorEnabled,
                        onNavigateToTopLevel = navigateToTopLevel,
                    )
                }
            }
        }
    }
}

@Composable
private fun CadrePrepNavHost(
    navController: NavHostController,
    startDestination: CadrePrepRoute,
    appContainer: AppContainer,
    aiTutorEnabled: Boolean,
    onNavigateToTopLevel: (TopLevelDestination) -> Unit,
) {
    val aiQuestionTutorViewModel: AiQuestionTutorViewModel = viewModel(
        factory = AiQuestionTutorViewModel.provideFactory(
            explainQuestionWithAiUseCase = appContainer.explainQuestionWithAiUseCase,
            aiTutorRepository = appContainer.aiTutorRepository,
            questionRepository = appContainer.questionRepository,
        ),
    )

    NavHost(
        navController = navController,
        startDestination = startDestination,
    ) {
        composable<OnboardingRoute> {
            val viewModel: OnboardingViewModel = viewModel(
                factory = OnboardingViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                ),
            )
            OnboardingScreen(
                viewModel = viewModel,
                onFinished = {
                    navController.navigate(HomeRoute) {
                        popUpTo<OnboardingRoute> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable<HomeRoute> {
            val viewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    practiceRepository = appContainer.practiceRepository,
                    mockAttemptRepository = appContainer.mockAttemptRepository,
                    analyticsRepository = appContainer.analyticsRepository,
                    dailyChallengeRepository = appContainer.dailyChallengeRepository,
                    accountRepository = appContainer.accountRepository,
                    syncRepository = appContainer.syncRepository,
                    contentPackRepository = appContainer.contentPackRepository,
                    autoSubmitExpiredAttemptUseCase = appContainer.autoSubmitExpiredAttemptUseCase,
                    restoreActiveMockAttemptUseCase = appContainer.restoreActiveMockAttemptUseCase,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                ),
            )
            HomeScreen(
                viewModel = viewModel,
                onOpenExamsDirectory = { onNavigateToTopLevel(TopLevelDestination.EXAMS) },
                onOpenAuthority = { authorityId ->
                    navController.navigate(AuthorityDetailRoute(authorityId))
                },
                onOpenSettings = { navController.navigate(SettingsRoute) },
                onOpenPractice = { onNavigateToTopLevel(TopLevelDestination.PRACTICE) },
                onResumeSession = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
                onOpenMocks = { onNavigateToTopLevel(TopLevelDestination.MOCKS) },
                onResumeMockAttempt = { attemptId ->
                    navController.navigate(MockRunnerRoute(attemptId))
                },
                onOpenMockResult = { attemptId ->
                    navController.navigate(MockResultRoute(attemptId))
                },
                onOpenDailyChallenge = {
                    navController.navigate(DailyChallengeRoute)
                },
                onOpenMistakes = {
                    navController.navigate(MistakesHubRoute())
                },
                onOpenAnalytics = {
                    onNavigateToTopLevel(TopLevelDestination.PROGRESS)
                },
                onOpenPracticeSetup = { mode, subjectId, topicId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = mode.name,
                            subjectId = subjectId,
                            topicId = topicId,
                        ),
                    )
                },
                onOpenPracticeResult = { sessionId ->
                    navController.navigate(PracticeResultRoute(sessionId))
                },
                onOpenAccount = { navController.navigate(AccountRoute) },
                onOpenContentPacks = { navController.navigate(ContentPacksRoute) },
                aiTutorEnabled = aiTutorEnabled,
                onOpenAiHub = { navController.navigate(AiHubRoute) },
            )
        }

        composable<ExamsRoute> {
            val viewModel: DirectoryViewModel = viewModel(
                factory = DirectoryViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                ),
            )
            DirectoryScreen(
                viewModel = viewModel,
                onAuthorityClick = { authorityId ->
                    navController.navigate(AuthorityDetailRoute(authorityId))
                },
                onExamProfileClick = { profileId ->
                    navController.navigate(ExamProfileDetailRoute(profileId))
                },
            )
        }

        composable<AuthorityDetailRoute> { backStackEntry ->
            val route: AuthorityDetailRoute = backStackEntry.toRoute()
            val viewModel: DirectoryViewModel = viewModel(
                factory = DirectoryViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                ),
            )
            AuthorityDetailScreen(
                authorityId = route.authorityId,
                directoryViewModel = viewModel,
                preferencesRepository = appContainer.preferencesRepository,
                onNavigateBack = { navController.popBackStack() },
                onExamProfileClick = { profileId ->
                    navController.navigate(ExamProfileDetailRoute(profileId))
                },
            )
        }

        composable<ExamProfileDetailRoute> { backStackEntry ->
            val route: ExamProfileDetailRoute = backStackEntry.toRoute()
            val viewModel: DirectoryViewModel = viewModel(
                factory = DirectoryViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                ),
            )
            ExamProfileDetailScreen(
                profileId = route.profileId,
                directoryViewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onStartExamPractice = { examId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = PracticeMode.EXAM.name,
                            examProfileId = examId,
                        ),
                    )
                },
            )
        }

        composable<PracticeRoute> {
            val viewModel: PracticeHubViewModel = viewModel(
                factory = PracticeHubViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    practiceRepository = appContainer.practiceRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                ),
            )
            PracticeHubScreen(
                viewModel = viewModel,
                onOpenSetup = { mode, subjectId, topicId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = mode.name,
                            subjectId = subjectId,
                            topicId = topicId,
                        ),
                    )
                },
                onResumeSession = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
                onOpenBookmarks = { navController.navigate(BookmarksRoute) },
                onOpenHistory = { navController.navigate(PracticeHistoryRoute) },
                onOpenMistakes = { navController.navigate(MistakesHubRoute()) },
            )
        }

        composable<PracticeSetupRoute> { backStackEntry ->
            val route: PracticeSetupRoute = backStackEntry.toRoute()
            val mode = runCatching { PracticeMode.valueOf(route.modeName) }
                .getOrDefault(PracticeMode.SUBJECT)
            val viewModel: PracticeSetupViewModel = viewModel(
                factory = PracticeSetupViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    practiceRepository = appContainer.practiceRepository,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                    initialMode = mode,
                    initialSubjectId = route.subjectId,
                    initialTopicId = route.topicId,
                    initialExamProfileId = route.examProfileId,
                ),
            )
            PracticeSetupScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onSessionStarted = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId)) {
                        popUpTo<PracticeSetupRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<PracticeRunnerRoute> { backStackEntry ->
            val route: PracticeRunnerRoute = backStackEntry.toRoute()
            val viewModel: PracticeRunnerViewModel = viewModel(
                factory = PracticeRunnerViewModel.provideFactory(
                    sessionId = route.sessionId,
                    practiceRepository = appContainer.practiceRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    questionReportRepository = appContainer.questionReportRepository,
                    clock = appContainer.clock,
                    dispatchers = appContainer.dispatchers,
                ),
            )
            PracticeRunnerScreen(
                viewModel = viewModel,
                onNavigateToResult = { completedSessionId ->
                    navController.navigate(PracticeResultRoute(completedSessionId)) {
                        popUpTo<PracticeRunnerRoute> { inclusive = true }
                    }
                },
                onExitForLater = { navController.popBackStack() },
                aiTutorEnabled = aiTutorEnabled,
                onAskAiTutor = { question, selectedOptionId ->
                    aiQuestionTutorViewModel.openForQuestion(
                        AiQuestionContext.fromQuestion(question, selectedOptionId),
                    )
                },
            )
        }

        composable<PracticeResultRoute> { backStackEntry ->
            val route: PracticeResultRoute = backStackEntry.toRoute()
            val viewModel: PracticeResultViewModel = viewModel(
                factory = PracticeResultViewModel.provideFactory(
                    sessionId = route.sessionId,
                    practiceRepository = appContainer.practiceRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    questionReportRepository = appContainer.questionReportRepository,
                ),
            )
            PracticeResultScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onDoneToHub = {
                    val popped = navController.popBackStack(PracticeRoute, inclusive = false)
                    if (!popped) {
                        navController.navigate(PracticeRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = false
                            }
                            launchSingleTop = true
                        }
                    }
                },
                aiTutorEnabled = aiTutorEnabled,
                onAskAiTutor = { question, selectedOptionId ->
                    aiQuestionTutorViewModel.openForQuestion(
                        AiQuestionContext.fromQuestion(question, selectedOptionId),
                    )
                },
            )
        }

        composable<BookmarksRoute> {
            val viewModel: BookmarksViewModel = viewModel(
                factory = BookmarksViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    practiceRepository = appContainer.practiceRepository,
                ),
            )
            BookmarksScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onSessionStarted = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
            )
        }

        composable<PracticeHistoryRoute> {
            val viewModel: PracticeHistoryViewModel = viewModel(
                factory = PracticeHistoryViewModel.provideFactory(
                    practiceRepository = appContainer.practiceRepository,
                ),
            )
            PracticeHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenCompletedSession = { sessionId ->
                    navController.navigate(PracticeResultRoute(sessionId))
                },
                onResumeSession = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
            )
        }

        composable<MocksRoute> {
            val viewModel: MockHubViewModel = viewModel(
                factory = MockHubViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    blueprintRepository = appContainer.mockBlueprintRepository,
                    attemptRepository = appContainer.mockAttemptRepository,
                    questionRepository = appContainer.questionRepository,
                    autoSubmitExpiredAttemptUseCase = appContainer.autoSubmitExpiredAttemptUseCase,
                    restoreActiveMockAttemptUseCase = appContainer.restoreActiveMockAttemptUseCase,
                ),
            )
            MockHubScreen(
                viewModel = viewModel,
                onCreateCustomMock = { authorityId, examId ->
                    navController.navigate(
                        CustomMockSetupRoute(
                            authorityId = authorityId,
                            examId = examId,
                        ),
                    )
                },
                onOpenBriefing = { blueprintId ->
                    navController.navigate(MockBriefingRoute(blueprintId))
                },
                onResumeAttempt = { attemptId ->
                    navController.navigate(MockRunnerRoute(attemptId))
                },
                onOpenHistory = {
                    navController.navigate(MockHistoryRoute)
                },
            )
        }

        composable<CustomMockSetupRoute> { backStackEntry ->
            val route: CustomMockSetupRoute = backStackEntry.toRoute()
            val viewModel: CustomMockSetupViewModel = viewModel(
                factory = CustomMockSetupViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    blueprintRepository = appContainer.mockBlueprintRepository,
                    initialAuthorityId = route.authorityId,
                    initialExamId = route.examId,
                ),
            )
            CustomMockSetupScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onBlueprintCreated = { blueprintId ->
                    navController.navigate(MockBriefingRoute(blueprintId)) {
                        popUpTo<CustomMockSetupRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<MockBriefingRoute> { backStackEntry ->
            val route: MockBriefingRoute = backStackEntry.toRoute()
            val viewModel: MockBriefingViewModel = viewModel(
                factory = MockBriefingViewModel.provideFactory(
                    blueprintId = route.blueprintId,
                    blueprintRepository = appContainer.mockBlueprintRepository,
                    directoryRepository = appContainer.directoryRepository,
                    questionRepository = appContainer.questionRepository,
                    startMockAttemptUseCase = appContainer.startMockAttemptUseCase,
                ),
            )
            MockBriefingScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onAttemptStarted = { attemptId ->
                    navController.navigate(MockRunnerRoute(attemptId)) {
                        popUpTo<MockBriefingRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<MockRunnerRoute> { backStackEntry ->
            val route: MockRunnerRoute = backStackEntry.toRoute()
            val viewModel: MockRunnerViewModel = viewModel(
                factory = MockRunnerViewModel.provideFactory(
                    attemptId = route.attemptId,
                    attemptRepository = appContainer.mockAttemptRepository,
                    getRemainingTimeUseCase = appContainer.getRemainingTimeUseCase,
                    saveMockAnswerUseCase = com.azanahmed.cadreprep.feature.mockexam.domain.SaveMockAnswerUseCase(
                        appContainer.mockAttemptRepository,
                    ),
                    clearMockAnswerUseCase = com.azanahmed.cadreprep.feature.mockexam.domain.ClearMockAnswerUseCase(
                        appContainer.mockAttemptRepository,
                    ),
                    toggleMarkForReviewUseCase = com.azanahmed.cadreprep.feature.mockexam.domain.ToggleMarkForReviewUseCase(
                        appContainer.mockAttemptRepository,
                    ),
                    submitMockAttemptUseCase = com.azanahmed.cadreprep.feature.mockexam.domain.SubmitMockAttemptUseCase(
                        appContainer.mockAttemptRepository,
                    ),
                    autoSubmitExpiredAttemptUseCase = appContainer.autoSubmitExpiredAttemptUseCase,
                    clock = appContainer.clock,
                    dispatchers = appContainer.dispatchers,
                ),
            )
            MockRunnerScreen(
                viewModel = viewModel,
                onNavigateToResult = { finalizedAttemptId ->
                    navController.navigate(MockResultRoute(finalizedAttemptId)) {
                        popUpTo<MockRunnerRoute> { inclusive = true }
                    }
                },
                onExitForLater = { navController.popBackStack() },
            )
        }

        composable<MockResultRoute> { backStackEntry ->
            val route: MockResultRoute = backStackEntry.toRoute()
            val viewModel: MockResultViewModel = viewModel(
                factory = MockResultViewModel.provideFactory(
                    attemptId = route.attemptId,
                    attemptRepository = appContainer.mockAttemptRepository,
                    directoryRepository = appContainer.directoryRepository,
                    scoreMockAttemptUseCase = appContainer.scoreMockAttemptUseCase,
                ),
            )
            MockResultScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onReviewAnswers = { targetAttemptId ->
                    navController.navigate(MockReviewRoute(targetAttemptId))
                },
                onOpenHistory = {
                    navController.navigate(MockHistoryRoute)
                },
                onDoneToHub = {
                    val popped = navController.popBackStack(MocksRoute, inclusive = false)
                    if (!popped) {
                        navController.navigate(MocksRoute) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = false
                            }
                            launchSingleTop = true
                        }
                    }
                },
            )
        }

        composable<MockReviewRoute> { backStackEntry ->
            val route: MockReviewRoute = backStackEntry.toRoute()
            val viewModel: MockReviewViewModel = viewModel(
                factory = MockReviewViewModel.provideFactory(
                    attemptId = route.attemptId,
                    attemptRepository = appContainer.mockAttemptRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    questionReportRepository = appContainer.questionReportRepository,
                ),
            )
            MockReviewScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                aiTutorEnabled = aiTutorEnabled,
                onAskAiTutor = { question, selectedOptionId ->
                    aiQuestionTutorViewModel.openForQuestion(
                        AiQuestionContext.fromQuestion(question, selectedOptionId),
                    )
                },
            )
        }

        composable<MockHistoryRoute> {
            val viewModel: MockHistoryViewModel = viewModel(
                factory = MockHistoryViewModel.provideFactory(
                    attemptRepository = appContainer.mockAttemptRepository,
                    autoSubmitExpiredAttemptUseCase = appContainer.autoSubmitExpiredAttemptUseCase,
                ),
            )
            MockHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onResumeAttempt = { attemptId ->
                    navController.navigate(MockRunnerRoute(attemptId))
                },
                onOpenResult = { attemptId ->
                    navController.navigate(MockResultRoute(attemptId))
                },
            )
        }

        composable<ProgressRoute> {
            val viewModel: AnalyticsOverviewViewModel = viewModel(
                factory = AnalyticsOverviewViewModel.provideFactory(
                    analyticsRepository = appContainer.analyticsRepository,
                    practiceRepository = appContainer.practiceRepository,
                    startMistakesRevisionUseCase = appContainer.startMistakesRevisionUseCase,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                ),
            )
            AnalyticsOverviewScreen(
                viewModel = viewModel,
                onOpenMistakesHub = { navController.navigate(MistakesHubRoute()) },
                onOpenSubjectAnalytics = { subjectId ->
                    navController.navigate(SubjectAnalyticsRoute(subjectId))
                },
                onStartPracticeSession = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
                onOpenPracticeHub = { onNavigateToTopLevel(TopLevelDestination.PRACTICE) },
                aiTutorEnabled = aiTutorEnabled,
                onOpenAiStudyPlan = { navController.navigate(AiStudyPlanRoute()) },
                onOpenAiStudyNotes = { subjectId, topicId ->
                    navController.navigate(AiStudyMaterialRoute(subjectId = subjectId, topicId = topicId))
                },
            )
        }

        composable<SubjectAnalyticsRoute> { backStackEntry ->
            val route: SubjectAnalyticsRoute = backStackEntry.toRoute()
            val viewModel: SubjectAnalyticsViewModel = viewModel(
                factory = SubjectAnalyticsViewModel.provideFactory(
                    subjectId = route.subjectId,
                    analyticsRepository = appContainer.analyticsRepository,
                ),
            )
            SubjectAnalyticsDetailScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onPracticeSubject = { subjectId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = PracticeMode.SUBJECT.name,
                            subjectId = subjectId,
                        ),
                    )
                },
                onPracticeTopic = { subjectId, topicId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = PracticeMode.TOPIC.name,
                            subjectId = subjectId,
                            topicId = topicId,
                        ),
                    )
                },
                aiTutorEnabled = aiTutorEnabled,
                onOpenAiStudyNotes = { subjectId, topicId ->
                    navController.navigate(AiStudyMaterialRoute(subjectId = subjectId, topicId = topicId))
                },
            )
        }

        composable<MistakesHubRoute> { backStackEntry ->
            val route: MistakesHubRoute = backStackEntry.toRoute()
            val viewModel: MistakesHubViewModel = viewModel(
                factory = MistakesHubViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    revisionRepository = appContainer.revisionRepository,
                    bookmarkRepository = appContainer.bookmarkRepository,
                    startMistakesRevisionUseCase = appContainer.startMistakesRevisionUseCase,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                    initialSubjectId = route.subjectId,
                    initialTopicId = route.topicId,
                ),
            )
            MistakesHubScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenBookmarks = { navController.navigate(BookmarksRoute) },
                onSessionStarted = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
                aiTutorEnabled = aiTutorEnabled,
                onAskAiTutor = { questionId ->
                    aiQuestionTutorViewModel.openForQuestionId(questionId)
                },
            )
        }

        composable<DailyChallengeRoute> {
            val viewModel: DailyChallengeViewModel = viewModel(
                factory = DailyChallengeViewModel.provideFactory(
                    dailyChallengeRepository = appContainer.dailyChallengeRepository,
                    isDebugContentAllowed = appContainer.isDebugContentAllowed,
                ),
            )
            DailyChallengeScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenPracticeSession = { sessionId ->
                    navController.navigate(PracticeRunnerRoute(sessionId))
                },
                onViewChallengeResult = { sessionId ->
                    navController.navigate(PracticeResultRoute(sessionId))
                },
            )
        }

        composable<SettingsRoute> {
            val viewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    accountRepository = appContainer.accountRepository,
                    syncRepository = appContainer.syncRepository,
                    contentPackRepository = appContainer.contentPackRepository,
                    entitlementRepository = appContainer.entitlementRepository,
                    manageSavedAiArtifactsUseCase = appContainer.manageSavedAiArtifactsUseCase,
                    clock = appContainer.clock,
                ),
            )
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenAccount = { navController.navigate(AccountRoute) },
                onOpenContentPacks = { navController.navigate(ContentPacksRoute) },
                onOpenMembership = { navController.navigate(MembershipRoute) },
            )
        }

        composable<MembershipRoute> {
            val viewModel: MembershipViewModel = viewModel(
                factory = MembershipViewModel.provideFactory(
                    accountRepository = appContainer.accountRepository,
                    entitlementRepository = appContainer.entitlementRepository,
                    billingGateway = appContainer.billingGateway,
                    adConsentManager = appContainer.adConsentManager,
                ),
            )
            MembershipScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenAccount = { navController.navigate(AccountRoute) },
            )
        }

        composable<AccountRoute> {
            val viewModel: AccountViewModel = viewModel(
                factory = AccountViewModel.provideFactory(
                    accountRepository = appContainer.accountRepository,
                    syncRepository = appContainer.syncRepository,
                    syncOrchestrator = appContainer.syncOrchestrator,
                    preferencesRepository = appContainer.preferencesRepository,
                    firebaseEnvironment = appContainer.firebaseEnvironment,
                ),
            )
            AccountScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenContentPacks = { navController.navigate(ContentPacksRoute) },
            )
        }

        composable<ContentPacksRoute> {
            val viewModel: ContentPacksViewModel = viewModel(
                factory = ContentPacksViewModel.provideFactory(
                    contentPackRepository = appContainer.contentPackRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    connectivityMonitor = appContainer.connectivityMonitor,
                ),
            )
            ContentPacksScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }

        composable<AiHubRoute> {
            val viewModel: AiTutorHubViewModel = viewModel(
                factory = AiTutorHubViewModel.provideFactory(
                    preferencesRepository = appContainer.preferencesRepository,
                    analyticsRepository = appContainer.analyticsRepository,
                    manageSavedAiArtifactsUseCase = appContainer.manageSavedAiArtifactsUseCase,
                ),
            )
            AiTutorHubScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOpenStudyPlan = { focusSubjectId ->
                    navController.navigate(AiStudyPlanRoute(focusSubjectId))
                },
                onOpenStudyMaterial = { subjectId, topicId ->
                    navController.navigate(AiStudyMaterialRoute(subjectId = subjectId, topicId = topicId))
                },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }

        composable<AiStudyPlanRoute> { backStackEntry ->
            val route: AiStudyPlanRoute = backStackEntry.toRoute()
            val viewModel: AiStudyPlanViewModel = viewModel(
                factory = AiStudyPlanViewModel.provideFactory(
                    analyticsRepository = appContainer.analyticsRepository,
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    aiTutorRepository = appContainer.aiTutorRepository,
                    generateAiStudyPlanUseCase = appContainer.generateAiStudyPlanUseCase,
                    manageSavedAiArtifactsUseCase = appContainer.manageSavedAiArtifactsUseCase,
                    initialFocusSubjectId = route.focusSubjectId,
                ),
            )
            AiStudyPlanScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onLaunchAction = { day ->
                    when (day.actionType) {
                        StudyPlanActionType.PRACTICE_TOPIC -> {
                            navController.navigate(
                                PracticeSetupRoute(
                                    modeName = PracticeMode.TOPIC.name,
                                    subjectId = day.subjectId,
                                    topicId = day.topicId,
                                ),
                            )
                        }
                        StudyPlanActionType.REVISE_MISTAKES -> {
                            navController.navigate(
                                MistakesHubRoute(
                                    subjectId = day.subjectId,
                                    topicId = day.topicId,
                                ),
                            )
                        }
                        StudyPlanActionType.PRACTICE_SUBJECT -> {
                            navController.navigate(
                                PracticeSetupRoute(
                                    modeName = PracticeMode.SUBJECT.name,
                                    subjectId = day.subjectId,
                                ),
                            )
                        }
                        StudyPlanActionType.DAILY_CHALLENGE -> {
                            navController.navigate(DailyChallengeRoute)
                        }
                        StudyPlanActionType.MOCK_BLUEPRINT -> {
                            onNavigateToTopLevel(TopLevelDestination.MOCKS)
                        }
                    }
                },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }

        composable<AiStudyMaterialRoute> { backStackEntry ->
            val route: AiStudyMaterialRoute = backStackEntry.toRoute()
            val viewModel: AiStudyMaterialViewModel = viewModel(
                factory = AiStudyMaterialViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                    aiTutorRepository = appContainer.aiTutorRepository,
                    generateAiStudyMaterialUseCase = appContainer.generateAiStudyMaterialUseCase,
                    manageSavedAiArtifactsUseCase = appContainer.manageSavedAiArtifactsUseCase,
                    initialSubjectId = route.subjectId,
                    initialTopicId = route.topicId,
                ),
            )
            AiStudyMaterialScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onPracticeTopic = { subjectId, topicId ->
                    navController.navigate(
                        PracticeSetupRoute(
                            modeName = PracticeMode.TOPIC.name,
                            subjectId = subjectId,
                            topicId = topicId,
                        ),
                    )
                },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }
    }

    AiTutorBottomSheet(
        viewModel = aiQuestionTutorViewModel,
        onOpenSettings = { navController.navigate(SettingsRoute) },
    )
}
