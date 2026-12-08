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
import com.metrik.app.ui.calculators.ConverterScreen
import com.metrik.app.ui.home.HomeViewModel
import com.metrik.app.ui.pricebook.PriceBookScreen
import com.metrik.app.ui.projects.ProjectDetailScreen
import com.metrik.app.ui.projects.ProjectEditScreen
import com.metrik.app.ui.company.CompanyProfileScreen
import com.metrik.app.ui.settings.CustomCurrenciesScreen
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
                val vm: HomeViewModel = hiltViewModel()
                val recent by vm.recent.collectAsStateWithLifecycle()
                HomeScreen(
                    preferences = preferences,
                    onOpenCalculators = { navController.navigateToTopLevel(TopLevelDestination.CALCULATORS) },
                    onOpenProjects = { navController.navigateToTopLevel(TopLevelDestination.PROJECTS) },
                    recent = recent,
                    onOpenProject = { navController.navigate(ProjectDetailRoute(it)) },
                )
            }
            composable<CalculatorHubRoute> {
                CalculatorHubScreen(onOpen = { type -> navController.navigate(CalculatorRoute(type.name)) })
            }
            composable<CalculatorRoute> { entry ->
                val route = entry.toRoute<CalculatorRoute>()
                if (route.type == CalculatorType.CONVERTER.name) {
                    ConverterScreen(onBack = { navController.popBackStack() })
                } else {
                    CalculatorScreen(
                        onBack = { navController.popBackStack() },
                        onOpenProject = { id -> navController.navigate(ProjectDetailRoute(id)) },
                    )
                }
            }
            composable<ProjectsRoute> {
                ProjectsScreen(
                    onOpen = { navController.navigate(ProjectDetailRoute(it)) },
                    onCreate = { navController.navigate(ProjectEditRoute()) },
                    onEdit = { navController.navigate(ProjectEditRoute(it)) },
                )
            }
            composable<ProjectEditRoute> { entry ->
                val isNew = entry.toRoute<ProjectEditRoute>().projectId <= 0
                ProjectEditScreen(
                    onBack = { navController.popBackStack() },
                    onSaved = { id ->
                        navController.popBackStack()
                        if (isNew) navController.navigate(ProjectDetailRoute(id))
                    },
                )
            }
            composable<ProjectDetailRoute> {
                ProjectDetailScreen(
                    onBack = { navController.popBackStack() },
                    onEditProject = { navController.navigate(ProjectEditRoute(it)) },
                    onOpenCalculator = { type, projectId, itemId -> navController.navigate(CalculatorRoute(type.name, projectId, itemId)) },
                    onOpenPriceBook = { navController.navigate(PriceBookRoute(it)) },
                    onOpenCompanyProfile = { navController.navigate(CompanyProfileRoute) },
                )
            }
            composable<CompanyProfileRoute> { CompanyProfileScreen(onBack = { navController.popBackStack() }) }
            composable<PriceBookRoute> { PriceBookScreen(onBack = { navController.popBackStack() }) }
            composable<CustomCurrenciesRoute> { CustomCurrenciesScreen(onBack = { navController.popBackStack() }) }
            composable<SettingsRoute> {
                SettingsScreen(
                    preferences = preferences,
                    onOpenPriceBook = { navController.navigate(PriceBookRoute()) },
                    onOpenCustomCurrencies = { navController.navigate(CustomCurrenciesRoute) },
                    onOpenCompanyProfile = { navController.navigate(CompanyProfileRoute) },
                )
            }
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
