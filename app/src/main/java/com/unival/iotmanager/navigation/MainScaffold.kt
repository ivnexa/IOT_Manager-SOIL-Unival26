package com.unival.iotmanager.navigation

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.unival.iotmanager.presentation.AppViewModelFactory
import com.unival.iotmanager.presentation.control.ControlScreen
import com.unival.iotmanager.presentation.control.ControlViewModel
import com.unival.iotmanager.presentation.dashboard.DashboardScreen
import com.unival.iotmanager.presentation.dashboard.DashboardViewModel
import com.unival.iotmanager.presentation.history.HistoryScreen
import com.unival.iotmanager.presentation.history.HistoryViewModel
import com.unival.iotmanager.presentation.settings.SettingsScreen
import com.unival.iotmanager.presentation.settings.SettingsViewModel

@Composable
fun MainScaffold(
    factory: AppViewModelFactory,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        modifier = modifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        bottomBar = {
            NavigationBar {
                bottomNavItems.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, contentDescription = item.label) },
                        label = { Text(item.label) },
                    )
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Routes.DASHBOARD,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            composable(Routes.DASHBOARD) {
                val viewModel: DashboardViewModel = viewModel(factory = factory)
                DashboardScreen(viewModel = viewModel, onLogout = onLogout)
            }
            composable(Routes.CONTROL) {
                val viewModel: ControlViewModel = viewModel(factory = factory)
                ControlScreen(viewModel = viewModel)
            }
            composable(Routes.HISTORY) {
                val viewModel: HistoryViewModel = viewModel(factory = factory)
                HistoryScreen(viewModel = viewModel)
            }
            composable(Routes.SETTINGS) {
                val viewModel: SettingsViewModel = viewModel(factory = factory)
                SettingsScreen(viewModel = viewModel)
            }
        }
    }
}
