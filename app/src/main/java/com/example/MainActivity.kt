package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.model.ExportConfig
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.HelfrexCutTheme
import com.example.viewmodel.EditorViewModel
import com.example.viewmodel.MainViewModel

private object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val EDITOR = "editor/{projectId}"

    fun editor(projectId: String) = "editor/$projectId"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val appContainer = AppContainer(applicationContext)

        setContent {
            EditexApp(appContainer)
        }
    }
}

@Composable
private fun EditexApp(container: AppContainer) {
    val mainViewModel: MainViewModel = viewModel(
        factory = MainViewModel.Factory(container.projectRepository, container.preferences),
    )
    val prefs by mainViewModel.studioPreferences.collectAsStateWithLifecycle()
    val projects by mainViewModel.projects.collectAsStateWithLifecycle()
    val appStrings = remember(prefs.language) { stringsFor(prefs.language) }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Routes.HOME
    val showBottomBar = currentRoute == Routes.HOME || currentRoute == Routes.SETTINGS

    HelfrexCutTheme(darkTheme = prefs.darkTheme) {
        CompositionLocalProvider(LocalAppStrings provides appStrings) {
            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (showBottomBar) WindowInsets.safeDrawing else WindowInsets(0.dp),
                bottomBar = {
                    if (showBottomBar) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            val homeSelected = currentRoute == Routes.HOME
                            NavigationBarItem(
                                selected = homeSelected,
                                onClick = {
                                    navController.navigate(Routes.HOME) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (homeSelected) Icons.Rounded.Home else Icons.Outlined.Home,
                                        contentDescription = appStrings.navHome,
                                    )
                                },
                                label = { Text(appStrings.navHome) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_home_tab"),
                            )

                            val settingsSelected = currentRoute == Routes.SETTINGS
                            NavigationBarItem(
                                selected = settingsSelected,
                                onClick = {
                                    navController.navigate(Routes.SETTINGS) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (settingsSelected) Icons.Rounded.Settings else Icons.Outlined.Settings,
                                        contentDescription = appStrings.navSettings,
                                    )
                                },
                                label = { Text(appStrings.navSettings) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                                modifier = Modifier.testTag("nav_settings_tab"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(if (showBottomBar) innerPadding else androidx.compose.foundation.layout.PaddingValues(0.dp)),
                ) {
                    val context = LocalContext.current
                    NavHost(
                        navController = navController,
                        startDestination = Routes.HOME,
                        enterTransition = { fadeIn(animationSpec = tween(220)) },
                        exitTransition = { fadeOut(animationSpec = tween(180)) },
                    ) {
                        composable(Routes.HOME) {
                            HomeScreen(
                                projects = projects,
                                defaultRatio = prefs.defaultRatio,
                                onOpenProject = { id ->
                                    navController.navigate(Routes.editor(id))
                                },
                                onCreateFromUris = { uris, ratio ->
                                    mainViewModel.createProjectFromUris(
                                        context = context,
                                        uris = uris,
                                        titlePrefix = appStrings.appName,
                                        ratio = ratio,
                                        onCreated = { id -> navController.navigate(Routes.editor(id)) },
                                    )
                                },
                                onCreateDemo = { ratio ->
                                    mainViewModel.createDemoProject(
                                        title = "${appStrings.appName} Studio",
                                        ratio = ratio,
                                        onCreated = { id -> navController.navigate(Routes.editor(id)) },
                                    )
                                },
                                onRenameProject = mainViewModel::renameProject,
                                onDuplicateProject = mainViewModel::duplicateProject,
                                onDeleteProject = mainViewModel::deleteProject,
                            )
                        }

                        composable(Routes.SETTINGS) {
                            SettingsScreen(
                                preferences = prefs,
                                onLanguageChange = mainViewModel::setLanguage,
                                onDarkThemeChange = mainViewModel::setDarkTheme,
                                onDefaultRatioChange = mainViewModel::setDefaultRatio,
                                onDefaultResolutionChange = mainViewModel::setDefaultResolution,
                                onDefaultFpsChange = mainViewModel::setDefaultFps,
                                onAutoSaveChange = mainViewModel::setAutoSave,
                            )
                        }

                        composable(
                            route = Routes.EDITOR,
                            arguments = listOf(navArgument("projectId") { type = NavType.StringType }),
                            enterTransition = {
                                slideInHorizontally(initialOffsetX = { it / 3 }, animationSpec = tween(260)) +
                                    scaleIn(initialScale = 0.96f, animationSpec = tween(260)) +
                                    fadeIn(animationSpec = tween(220))
                            },
                            exitTransition = {
                                slideOutHorizontally(targetOffsetX = { it / 3 }, animationSpec = tween(220)) +
                                    fadeOut(animationSpec = tween(180))
                            },
                        ) { entry ->
                            val projectId = entry.arguments?.getString("projectId") ?: return@composable
                            val editorViewModel: EditorViewModel = viewModel(
                                key = "editor_$projectId",
                                factory = EditorViewModel.Factory(
                                    projectId = projectId,
                                    repository = container.projectRepository,
                                    context = context,
                                    defaultExportConfig = ExportConfig(
                                        resolution = prefs.defaultResolution,
                                        fps = prefs.defaultFps,
                                        highQuality = true,
                                    ),
                                    autoSaveEnabled = prefs.autoSave,
                                ),
                            )
                            EditorScreen(
                                viewModel = editorViewModel,
                                onNavigateBack = { navController.popBackStack() },
                            )
                        }
                    }
                }
            }
        }
    }
}
