package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Scalable module registry for NORTHSTAR.
 * Phase 1 modules plus the Total Focus Suite (Minimalist Launcher, Social Media Shield,
 * Pomodoro Engine, and Focus Wallpaper Studio).
 */
enum class NorthstarDestination(
    val route: String,
    val label: String,
    val shortLabel: String,
    val section: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val showInBottomBar: Boolean = false,
) {
    DASHBOARD(
        route = "dashboard",
        label = "Overview",
        shortLabel = "Home",
        section = "COMMAND",
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        showInBottomBar = true,
    ),
    TOTAL_FOCUS(
        route = "total_focus",
        label = "Total Focus",
        shortLabel = "Focus",
        section = "COMMAND",
        selectedIcon = Icons.Rounded.Shield,
        unselectedIcon = Icons.Outlined.Shield,
        showInBottomBar = false,
    ),
    CHIEF_OF_STAFF(
        route = "chief_of_staff",
        label = "AI Chief of Staff",
        shortLabel = "Chief",
        section = "COMMAND",
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        showInBottomBar = true,
    ),
    TASKS(
        route = "tasks",
        label = "Tasks",
        shortLabel = "Tasks",
        section = "EXECUTION",
        selectedIcon = Icons.Rounded.CheckCircle,
        unselectedIcon = Icons.Outlined.CheckCircle,
        showInBottomBar = true,
    ),
    PLANNER(
        route = "planner",
        label = "Daily Planner",
        shortLabel = "Plan",
        section = "EXECUTION",
        selectedIcon = Icons.Rounded.CalendarToday,
        unselectedIcon = Icons.Outlined.CalendarToday,
        showInBottomBar = true,
    ),
    PROJECTS(
        route = "projects",
        label = "Projects",
        shortLabel = "Projects",
        section = "STRATEGY",
        selectedIcon = Icons.Rounded.Folder,
        unselectedIcon = Icons.Outlined.FolderOpen,
        showInBottomBar = false,
    ),
    GOALS(
        route = "goals",
        label = "Goals & Habits",
        shortLabel = "Goals",
        section = "STRATEGY",
        selectedIcon = Icons.Rounded.Flag,
        unselectedIcon = Icons.Outlined.Flag,
        showInBottomBar = false,
    ),
    CAPTURE(
        route = "capture",
        label = "Quick Capture",
        shortLabel = "Capture",
        section = "CAPTURE",
        selectedIcon = Icons.Rounded.Bolt,
        unselectedIcon = Icons.Outlined.Bolt,
        showInBottomBar = true,
    ),
    SETTINGS(
        route = "settings",
        label = "Settings & Export",
        shortLabel = "Settings",
        section = "SYSTEM",
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        showInBottomBar = false,
    );

    companion object {
        val bottomBarDestinations: List<NorthstarDestination> =
            entries.filter { it.showInBottomBar }

        val sidebarSections: List<Pair<String, List<NorthstarDestination>>> =
            entries.groupBy { it.section }.toList()
    }
}
