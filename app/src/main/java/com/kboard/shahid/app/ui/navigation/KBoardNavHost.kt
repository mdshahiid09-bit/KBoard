package com.kboard.shahid.app.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.ui.screens.AboutScreen
import com.kboard.shahid.app.ui.screens.AiPlaygroundScreen
import com.kboard.shahid.app.ui.screens.AiSettingsScreen
import com.kboard.shahid.app.ui.screens.BackupRestoreScreen
import com.kboard.shahid.app.ui.screens.ClipboardSettingsScreen
import com.kboard.shahid.app.ui.screens.HomeScreen
import com.kboard.shahid.app.ui.screens.PersonalDictionaryScreen
import com.kboard.shahid.app.ui.screens.PrivacyScreen
import com.kboard.shahid.app.ui.screens.SettingsHubScreen
import com.kboard.shahid.app.ui.screens.SetupWizardScreen
import com.kboard.shahid.app.ui.screens.SplashScreen
import com.kboard.shahid.app.ui.screens.ThemeStudioScreen
import com.kboard.shahid.app.ui.screens.TypingSettingsScreen

private data class BottomNavTab(val route: String, val label: String, val icon: ImageVector)

private val BOTTOM_TABS = listOf(
    BottomNavTab("home", "Home", Icons.Rounded.Home),
    BottomNavTab("ai", "AI", Icons.Rounded.AutoAwesome),
    BottomNavTab("themes", "Themes", Icons.Rounded.Palette),
    BottomNavTab("settings", "Settings", Icons.Rounded.Settings)
)

@Composable
fun KBoardNavHost(
    container: AppContainer,
    settings: AppSettings,
    deepLinkRoute: String?,
    onConsumeDeepLink: () -> Unit
) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    LaunchedEffect(deepLinkRoute) {
        if (!deepLinkRoute.isNullOrBlank()) {
            val target = when (deepLinkRoute) {
                "permissions" -> "wizard/2"
                "ai" -> "ai"
                "themes" -> "themes"
                else -> "home"
            }
            navController.navigate(target) {
                launchSingleTop = true
            }
            onConsumeDeepLink()
        }
    }

    val showBottomBar = currentRoute in BOTTOM_TABS.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BOTTOM_TABS.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "splash",
            modifier = Modifier.padding(innerPadding),
            enterTransition = { fadeIn() },
            exitTransition = { fadeOut() },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None }
        ) {
            composable("splash") {
                SplashScreen(
                    onFinished = {
                        val dest = if (settings.onboardingCompleted) "home" else "wizard/0"
                        navController.navigate(dest) {
                            popUpTo("splash") { inclusive = true }
                        }
                    }
                )
            }
            composable("wizard/{step}") { entry ->
                val step = entry.arguments?.getString("step")?.toIntOrNull() ?: 0
                SetupWizardScreen(
                    container = container,
                    initialStep = step,
                    onDone = {
                        navController.navigate("home") {
                            popUpTo("wizard/{step}") { inclusive = true }
                        }
                    }
                )
            }
            composable("home") {
                HomeScreen(
                    container = container,
                    settings = settings,
                    onOpenWizard = { navController.navigate("wizard/0") },
                    onOpenPlayground = { navController.navigate("playground") },
                    onOpenAiSettings = { navController.navigate("ai") }
                )
            }
            composable("ai") {
                AiSettingsScreen(
                    container = container,
                    settings = settings,
                    onOpenPlayground = { navController.navigate("playground") }
                )
            }
            composable("playground") {
                AiPlaygroundScreen(
                    container = container,
                    settings = settings,
                    onBack = { navController.popBackStack() },
                    onOpenAiSettings = { navController.navigate("ai") }
                )
            }
            composable("themes") {
                ThemeStudioScreen(container = container, settings = settings)
            }
            composable("settings") {
                SettingsHubScreen(
                    onNavigate = { route -> navController.navigate(route) }
                )
            }
            composable("typing_settings") {
                TypingSettingsScreen(container = container, settings = settings, onBack = { navController.popBackStack() })
            }
            composable("dictionary") {
                PersonalDictionaryScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable("clipboard") {
                ClipboardSettingsScreen(container = container, settings = settings, onBack = { navController.popBackStack() })
            }
            composable("privacy") {
                PrivacyScreen(container = container, settings = settings, onBack = { navController.popBackStack() })
            }
            composable("backup") {
                BackupRestoreScreen(container = container, onBack = { navController.popBackStack() })
            }
            composable("about") {
                AboutScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
