package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.SaguaroApplication
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.LabScreen
import com.example.ui.screens.ModelDashboardScreen
import com.example.ui.screens.PreferencesScreen
import com.example.ui.theme.SaguaroTheme
import com.example.ui.viewmodel.ChatViewModel
import com.example.ui.viewmodel.LabViewModel
import com.example.ui.viewmodel.ModelDashboardViewModel
import com.example.ui.viewmodel.PresetsViewModel
import com.example.ui.viewmodel.ThemeViewModel
import kotlinx.serialization.Serializable

@Serializable
data object ChatRoute

@Serializable
data object ModelsRoute

@Serializable
data object LabRoute

@Serializable
data object PreferencesRoute

private data class NavDestinationItem(
    val route: Any,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun SaguaroApp(app: SaguaroApplication) {
    val themeViewModel: ThemeViewModel = viewModel(factory = ThemeViewModel.factory(app))
    val themeSettings by themeViewModel.themeSettings.collectAsStateWithLifecycle()

    SaguaroTheme(settings = themeSettings) {
        val navController = rememberNavController()
        val snackbarHostState = remember { SnackbarHostState() }
        val navBackStackEntry by navController.currentBackStackEntryAsState()
        val currentDestination = navBackStackEntry?.destination

        val destinations = remember {
            listOf(
                NavDestinationItem(
                    route = ChatRoute,
                    labelRes = R.string.nav_chat,
                    selectedIcon = Icons.Rounded.Forum,
                    unselectedIcon = Icons.Outlined.Forum,
                    testTag = "nav_chat"
                ),
                NavDestinationItem(
                    route = ModelsRoute,
                    labelRes = R.string.nav_models,
                    selectedIcon = Icons.Rounded.Memory,
                    unselectedIcon = Icons.Outlined.Memory,
                    testTag = "nav_models"
                ),
                NavDestinationItem(
                    route = LabRoute,
                    labelRes = R.string.nav_lab,
                    selectedIcon = Icons.Rounded.Science,
                    unselectedIcon = Icons.Outlined.Science,
                    testTag = "nav_lab"
                ),
                NavDestinationItem(
                    route = PreferencesRoute,
                    labelRes = R.string.nav_preferences,
                    selectedIcon = Icons.Rounded.Tune,
                    unselectedIcon = Icons.Outlined.Tune,
                    testTag = "nav_preferences"
                )
            )
        }

        fun navigateTopLevel(route: Any) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }

        val chatViewModel: ChatViewModel = viewModel(factory = ChatViewModel.factory(app))
        val modelDashboardViewModel: ModelDashboardViewModel = viewModel(factory = ModelDashboardViewModel.factory(app))
        val labViewModel: LabViewModel = viewModel(factory = LabViewModel.factory(app))
        val presetsViewModel: PresetsViewModel = viewModel(factory = PresetsViewModel.factory(app))

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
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
                    if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets(0))
                        ) {
                            destinations.forEach { dest ->
                                val selected = currentDestination?.hasRoute(dest.route::class) == true
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = ChatRoute
                        ) {
                            composable<ChatRoute> {
                                ChatScreen(
                                    viewModel = chatViewModel,
                                    snackbarHostState = snackbarHostState,
                                    onNavigateToModels = { navigateTopLevel(ModelsRoute) },
                                    onNavigateToLab = { navigateTopLevel(LabRoute) }
                                )
                            }
                            composable<ModelsRoute> {
                                ModelDashboardScreen(
                                    viewModel = modelDashboardViewModel,
                                    snackbarHostState = snackbarHostState
                                )
                            }
                            composable<LabRoute> {
                                LabScreen(
                                    viewModel = labViewModel,
                                    snackbarHostState = snackbarHostState
                                )
                            }
                            composable<PreferencesRoute> {
                                PreferencesScreen(
                                    themeViewModel = themeViewModel,
                                    presetsViewModel = presetsViewModel,
                                    snackbarHostState = snackbarHostState
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
