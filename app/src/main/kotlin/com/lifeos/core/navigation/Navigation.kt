package com.lifeos.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lifeos.feature.dashboard.DashboardScreen
import com.lifeos.feature.planner.PlannerScreen
import com.lifeos.feature.routine.RoutineScreen
import com.lifeos.feature.settings.SettingsScreen

private enum class Destination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    ROUTINE("routine", "Routine", Icons.AutoMirrored.Filled.List),
    PLANNER("planner", "Planner", Icons.Filled.DateRange),
    NOTIFICATIONS("notifications", "Alerts", Icons.Filled.Notifications),
    SETTINGS("settings", "Settings", Icons.Filled.Settings)
}

@Composable
fun LifeOsNavigation() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    Scaffold(bottomBar = {
        NavigationBar {
            Destination.entries.forEach { d ->
                NavigationBarItem(
                    selected = entry?.destination?.route == d.route,
                    onClick = {
                        nav.navigate(d.route) {
                            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    icon = { Icon(d.icon, contentDescription = null) },
                    label = { Text(d.label, maxLines = 1) }
                )
            }
        }
    }) { padding ->
        NavHost(nav, startDestination = Destination.HOME.route, modifier = Modifier.padding(padding)) {
            composable("home") { DashboardScreen() }
            composable("routine") { RoutineScreen() }
            composable("planner") { PlannerScreen() }
            composable("notifications") { NotBuilt("Reminders are not active yet. They arrive in Phase 4.") }
            composable("settings") { SettingsScreen() }
        }
    }
}

@Composable
private fun NotBuilt(message: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(message, textAlign = TextAlign.Center)
    }
}
