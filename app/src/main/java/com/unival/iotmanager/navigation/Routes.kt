package com.unival.iotmanager.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val DASHBOARD = "dashboard"
    const val CONTROL = "control"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
}

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
)

val bottomNavItems = listOf(
    BottomNavItem(Routes.DASHBOARD, "Dashboard", Icons.Filled.Home),
    BottomNavItem(Routes.CONTROL, "Kontrol", Icons.Filled.PlayArrow),
    BottomNavItem(Routes.HISTORY, "Riwayat", Icons.Filled.DateRange),
    BottomNavItem(Routes.SETTINGS, "Pengaturan", Icons.Filled.Settings),
)
