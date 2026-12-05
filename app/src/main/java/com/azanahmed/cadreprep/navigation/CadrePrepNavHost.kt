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
import com.azanahmed.cadreprep.core.di.AppContainer
import com.azanahmed.cadreprep.feature.directory.AuthorityDetailScreen
import com.azanahmed.cadreprep.feature.directory.DirectoryScreen
import com.azanahmed.cadreprep.feature.directory.DirectoryViewModel
import com.azanahmed.cadreprep.feature.directory.ExamProfileDetailScreen
import com.azanahmed.cadreprep.feature.home.HomeScreen
import com.azanahmed.cadreprep.feature.home.HomeViewModel
import com.azanahmed.cadreprep.feature.onboarding.OnboardingScreen
import com.azanahmed.cadreprep.feature.onboarding.OnboardingViewModel
import com.azanahmed.cadreprep.feature.placeholders.MocksPlaceholderScreen
import com.azanahmed.cadreprep.feature.placeholders.PracticePlaceholderScreen
import com.azanahmed.cadreprep.feature.placeholders.ProgressPlaceholderScreen
import com.azanahmed.cadreprep.feature.settings.SettingsScreen
import com.azanahmed.cadreprep.feature.settings.SettingsViewModel

private val MediumWidthBreakpoint = 600.dp

@Composable
fun CadrePrepAppShell(
    appContainer: AppContainer,
    onboardingCompleted: Boolean,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isTopLevelDestination = TopLevelDestination.entries.any { topLevel ->
        currentDestination?.hierarchy?.any { it.hasRoute(topLevel.route::class) } == true
    }

    val navigateToTopLevel: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val startRoute: CadrePrepRoute = androidx.compose.runtime.remember {
        if (onboardingCompleted) HomeRoute else OnboardingRoute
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
    onNavigateToTopLevel: (TopLevelDestination) -> Unit,
) {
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
                ),
            )
            HomeScreen(
                viewModel = viewModel,
                onOpenExamsDirectory = { onNavigateToTopLevel(TopLevelDestination.EXAMS) },
                onOpenAuthority = { authorityId ->
                    navController.navigate(AuthorityDetailRoute(authorityId))
                },
                onOpenSettings = { navController.navigate(SettingsRoute) },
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
            )
        }

        composable<PracticeRoute> {
            PracticePlaceholderScreen(
                onOpenExamsDirectory = { onNavigateToTopLevel(TopLevelDestination.EXAMS) },
            )
        }

        composable<MocksRoute> {
            MocksPlaceholderScreen(
                onOpenExamsDirectory = { onNavigateToTopLevel(TopLevelDestination.EXAMS) },
            )
        }

        composable<ProgressRoute> {
            ProgressPlaceholderScreen(
                onOpenExamsDirectory = { onNavigateToTopLevel(TopLevelDestination.EXAMS) },
                onOpenSettings = { navController.navigate(SettingsRoute) },
            )
        }

        composable<SettingsRoute> {
            val viewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.provideFactory(
                    directoryRepository = appContainer.directoryRepository,
                    preferencesRepository = appContainer.preferencesRepository,
                ),
            )
            SettingsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
            )
        }
    }
}
