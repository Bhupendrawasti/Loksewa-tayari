package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.StudyApp
import com.example.ui.navigation.AffairsRoute
import com.example.ui.navigation.BookmarksRoute
import com.example.ui.navigation.HomeRoute
import com.example.ui.navigation.NoteReaderRoute
import com.example.ui.navigation.QuizRoute
import com.example.ui.navigation.RiddlesRoute
import com.example.ui.navigation.SearchRoute
import com.example.ui.navigation.SettingsRoute
import com.example.ui.navigation.SourceFeedRoute
import com.example.ui.navigation.SubjectDetailRoute
import com.example.ui.navigation.SubjectsRoute
import com.example.ui.screens.AffairsScreen
import com.example.ui.screens.BookmarksScreen
import com.example.ui.screens.GlobalSearchScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoteReaderScreen
import com.example.ui.screens.QuizScreen
import com.example.ui.screens.RiddlesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SourceFeedScreen
import com.example.ui.screens.SubjectDetailScreen
import com.example.ui.screens.SubjectsScreen
import com.example.ui.viewmodel.GaukhaneKathaViewModel
import com.example.ui.viewmodel.MainViewModel
import com.example.ui.viewmodel.McqViewModel
import com.example.ui.viewmodel.ReaderViewModel

private data class TopLevelTab(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val topLevelTabs = listOf(
    TopLevelTab(HomeRoute, R.string.tab_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelTab(SubjectsRoute, R.string.tab_subjects, Icons.Filled.Category, Icons.Outlined.Category, "nav_subjects"),
    TopLevelTab(BookmarksRoute, R.string.tab_bookmarks, Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder, "nav_bookmarks"),
    TopLevelTab(SettingsRoute, R.string.tab_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun AppRoot(
    app: StudyApp,
    mainViewModel: MainViewModel
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isTopLevel = currentDestination?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<SubjectsRoute>() ||
            dest.hasRoute<BookmarksRoute>() ||
            dest.hasRoute<SettingsRoute>()
    } ?: true

    fun navigateToTab(route: Any) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevel && !useRail) {
                    NavigationBar {
                        topLevelTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                SubjectsRoute -> currentDestination?.hasRoute<SubjectsRoute>() == true
                                BookmarksRoute -> currentDestination?.hasRoute<BookmarksRoute>() == true
                                SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isTopLevel && useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        topLevelTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                HomeRoute -> currentDestination?.hasRoute<HomeRoute>() == true
                                SubjectsRoute -> currentDestination?.hasRoute<SubjectsRoute>() == true
                                BookmarksRoute -> currentDestination?.hasRoute<BookmarksRoute>() == true
                                SettingsRoute -> currentDestination?.hasRoute<SettingsRoute>() == true
                                else -> false
                            }
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = HomeRoute,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        composable<HomeRoute> {
                            HomeScreen(
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                },
                                onOpenSubjects = { navigateToTab(SubjectsRoute) },
                                onOpenSubjectDetail = { subjectId ->
                                    navController.navigate(SubjectDetailRoute(subjectId = subjectId))
                                },
                                onOpenSourceFeed = { sourceId, title ->
                                    navController.navigate(SourceFeedRoute(sourceId = sourceId, title = title))
                                },
                                onOpenQuiz = { navController.navigate(QuizRoute) },
                                onOpenAffairs = { navController.navigate(AffairsRoute) },
                                onOpenRiddles = { navController.navigate(RiddlesRoute) },
                                onOpenSearch = { navController.navigate(SearchRoute) }
                            )
                        }

                        composable<SubjectsRoute> {
                            SubjectsScreen(
                                viewModel = mainViewModel,
                                onSelectSubject = { subjectId ->
                                    navController.navigate(SubjectDetailRoute(subjectId = subjectId))
                                }
                            )
                        }

                        composable<BookmarksRoute> {
                            BookmarksScreen(
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(viewModel = mainViewModel)
                        }

                        composable<SubjectDetailRoute> { backStackEntry ->
                            val args = backStackEntry.toRoute<SubjectDetailRoute>()
                            SubjectDetailScreen(
                                subjectId = args.subjectId,
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SourceFeedRoute> { backStackEntry ->
                            val args = backStackEntry.toRoute<SourceFeedRoute>()
                            SourceFeedScreen(
                                sourceId = args.sourceId,
                                title = args.title,
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<NoteReaderRoute> { backStackEntry ->
                            val args = backStackEntry.toRoute<NoteReaderRoute>()
                            val readerViewModel: ReaderViewModel = viewModel(
                                key = args.articleId,
                                factory = ReaderViewModel.Factory(
                                    articleId = args.articleId,
                                    repository = app.repository,
                                    oldQuestionsRepo = app.oldQuestionPapersRepository,
                                    preferences = app.preferences
                                )
                            )
                            NoteReaderScreen(
                                viewModel = readerViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<QuizRoute> {
                            val mcqViewModel: McqViewModel = viewModel(
                                factory = McqViewModel.Factory(app.mcqRepository)
                            )
                            QuizScreen(
                                viewModel = mcqViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<AffairsRoute> {
                            AffairsScreen(
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<RiddlesRoute> {
                            val gaukhaneViewModel: GaukhaneKathaViewModel = viewModel(
                                factory = GaukhaneKathaViewModel.Factory(app.gaukhaneKathaRepository)
                            )
                            RiddlesScreen(
                                viewModel = gaukhaneViewModel,
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SearchRoute> {
                            GlobalSearchScreen(
                                viewModel = mainViewModel,
                                onOpenArticle = { id ->
                                    navController.navigate(NoteReaderRoute(articleId = id))
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }
    }
}
