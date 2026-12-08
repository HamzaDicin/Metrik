package com.metrik.app.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.metrik.app.ui.calculators.CalculatorHubScreen
import com.metrik.app.ui.calculators.CalculatorScreen
import com.metrik.app.ui.home.HomeScreen
import com.metrik.app.ui.projects.ProjectsScreen
import com.metrik.app.ui.settings.SettingsScreen
import com.metrik.domain.model.CalculatorType
import com.metrik.domain.model.UserPreferences

@Composable
fun MetrikApp(
    preferences: UserPreferences,
    navController: NavHostController = rememberNavController(),
) {
    val backStack by navController.currentBackStackEntryAsState()
    val destination = backStack?.destination
    val showBottomBar = TopLevelDestination.entries.any { destination.isOn(it) }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    TopLevelDestination.entries.forEach { dest ->
                        val selected = destination.isOn(dest)
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navController.navigateToTopLevel(dest) },
                            icon = { Icon(if (selected) dest.selectedIcon else dest.icon, contentDescription = null) },
                            label = { Text(stringResource(dest.label)) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = HomeRoute,
            modifier = Modifier.padding(padding),
        ) {
            composable<HomeRoute> {
                HomeScreen(
                    preferences = preferences,
                    onOpenCalculators = { navController.navigateToTopLevel(TopLevelDestination.CALCULATORS) },
                    onOpenProjects = { navController.navigateToTopLevel(TopLevelDestination.PROJECTS) },
                )
            }
            composable<CalculatorHubRoute> {
                CalculatorHubScreen(onOpen = { type -> navController.navigate(CalculatorRoute(type.name)) })
            }
            composable<CalculatorRoute> { entry ->
                val route = entry.toRoute<CalculatorRoute>()
                val type = CalculatorType.entries.firstOrNull { it.name == route.type } ?: CalculatorType.CONCRETE
                CalculatorScreen(type = type, onBack = { navController.popBackStack() })
            }
            composable<ProjectsRoute> { ProjectsScreen() }
            composable<SettingsRoute> { SettingsScreen(preferences = preferences) }
        }
    }
}

private fun NavDestination?.isOn(dest: TopLevelDestination): Boolean =
    this?.hierarchy?.any { it.hasRoute(dest.routeClass) } == true

private fun NavHostController.navigateToTopLevel(dest: TopLevelDestination) {
    navigate(dest.route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
