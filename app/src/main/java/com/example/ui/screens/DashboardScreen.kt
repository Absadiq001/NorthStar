package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.FocusRuntimeController
import androidx.compose.runtime.getValue
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.DateUtils
import com.example.core.NorthstarDestination
import com.example.data.model.GoalStatus
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskStatus
import com.example.ui.components.DomainTagChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.MetricStatCard
import com.example.ui.components.NorthstarCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.DataLoadState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer

@Composable
fun DashboardScreen(
    uiState: NorthstarUiState,
    onNavigate: (NorthstarDestination) -> Unit,
    onAskChiefOfStaff: (String) -> Unit,
    onToggleTaskStatus: (TaskItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val today = DateUtils.todayIso()
    val openTasks = uiState.tasks.filter { it.statusEnum != TaskStatus.DONE }
    val completedTasks = uiState.tasks.count { it.statusEnum == TaskStatus.DONE }
    val priorityTasks = openTasks
        .sortedWith(compareByDescending<TaskItem> { it.priorityEnum.weight }.thenBy { it.dueDate.ifBlank { "9999-12-31" } })
        .take(5)
    val upcomingDeadlines = openTasks
        .filter { it.dueDate.isNotBlank() }
        .sortedBy { it.dueDate }
        .take(4)
    val activeGoals = uiState.goals.filter { it.statusEnum == GoalStatus.ACTIVE }.take(3)
    val activeProjects = uiState.projects.filter { it.statusEnum == ProjectStatus.ACTIVE }.take(3)
    val todayBlocks = uiState.plannerBlocks.filter { it.date == today }.sortedBy { it.startMinutes }
    val scheduledMinutesToday = todayBlocks.sumOf { it.durationMinutes }
    val unprocessedCaptures = uiState.captures.count { !it.processed }

    val isLoadingAny = uiState.tasksLoad is DataLoadState.Loading &&
        uiState.goalsLoad is DataLoadState.Loading

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        uiState.firstError?.let { err ->
            item {
                ErrorStateBanner(message = err)
            }
        }

        // 1. Daily Briefing Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(NavySurface),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_northstar_hero_1796244794132),
                    contentDescription = null,
                    modifier = Modifier.matchParentSize(),
                    contentScale = ContentScale.Crop,
                    alpha = 0.45f,
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    NavyVoid.copy(alpha = 0.94f),
                                    NavySurface.copy(alpha = 0.72f),
                                ),
                            ),
                        ),
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = DateUtils.fullDateHeader().uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = GoldAccent,
                        )
                        StatusPill(
                            label = "${uiState.profile?.dailyFocusHours ?: 6}h budget",
                            containerColor = GoldContainer,
                            contentColor = GoldAccent,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    val firstName = uiState.profile?.displayName
                        ?.trim()
                        ?.split(" ")
                        ?.firstOrNull()
                        ?.ifBlank { "Commander" }
                        ?: "Commander"
                    Text(
                        text = "${DateUtils.greetingForHour()}, $firstName",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    val statement = uiState.profile?.northStarStatement.orEmpty()
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (statement.isNotBlank()) {
                            statement
                        } else {
                            "Your Life. Your Ambition. One Direction."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = {
                                onAskChiefOfStaff(
                                    "Deliver my concise daily executive briefing based strictly on my saved tasks, goals, projects, and today's planner blocks. Separate Known Facts, Assumptions/Gaps, and my top 3 Recommended Actions.",
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyBright,
                                contentColor = Color(0xFF041423),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("dashboard_daily_briefing_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("AI Daily Briefing", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { onNavigate(NorthstarDestination.CAPTURE) },
                            modifier = Modifier.testTag("dashboard_quick_capture_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = GoldAccent,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Capture")
                        }
                    }
                }
            }
        }

        // 1B. Total Focus & Social Media Shield Quick-Launch Banner
        item {
            val timerState by FocusRuntimeController.timerState.collectAsStateWithLifecycle()
            val todayFocusMins = uiState.focusSessions.filter { it.date == today }.sumOf { it.loggedMinutes }
            val guardedCount = uiState.focusRules.count { it.isRestricted }
            val mins = timerState.remainingSeconds / 60
            val secs = timerState.remainingSeconds % 60
            val countdown = String.format(Locale.US, "%02d:%02d", mins, secs)

            NorthstarCard(
                accentBorder = if (timerState.isSessionActive) CoralAlert.copy(alpha = 0.55f) else SkyBright.copy(alpha = 0.35f),
                onClick = { onNavigate(NorthstarDestination.TOTAL_FOCUS) },
                modifier = Modifier.testTag("dashboard_total_focus_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (timerState.isSessionActive) CoralAlert else SkyBright,
                            modifier = Modifier.size(24.dp),
                        )
                        Column {
                            Text(
                                text = if (timerState.isSessionActive) {
                                    "Total Focus Active • $countdown"
                                } else {
                                    "Total Focus & Shield"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${DateUtils.formatDuration(todayFocusMins)} focused today • $guardedCount apps restricted • Launcher & Wallpaper",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (timerState.isSessionActive) "LOCKED" else "OPEN",
                        containerColor = if (timerState.isSessionActive) CoralContainer else SkyContainer,
                        contentColor = if (timerState.isSessionActive) CoralAlert else SkyBright,
                    )
                }
            }
        }

        // 2. Live Command Telemetry Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricStatCard(
                        label = "Open Tasks",
                        value = "${openTasks.size}",
                        detail = "$completedTasks completed",
                        icon = Icons.Rounded.TaskAlt,
                        accentColor = SkyBright,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_open_tasks"),
                        onClick = { onNavigate(NorthstarDestination.TASKS) },
                    )
                    MetricStatCard(
                        label = "Planned Today",
                        value = DateUtils.formatDuration(scheduledMinutesToday),
                        detail = "${todayBlocks.size} time blocks",
                        icon = Icons.Rounded.Schedule,
                        accentColor = GoldAccent,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_planned_today"),
                        onClick = { onNavigate(NorthstarDestination.PLANNER) },
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricStatCard(
                        label = "Active Goals",
                        value = "${uiState.goals.count { it.statusEnum == GoalStatus.ACTIVE }}",
                        detail = "${uiState.projects.count { it.statusEnum == ProjectStatus.ACTIVE }} active projects",
                        icon = Icons.Rounded.Flag,
                        accentColor = EmeraldOk,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_active_goals"),
                        onClick = { onNavigate(NorthstarDestination.GOALS) },
                    )
                    MetricStatCard(
                        label = "Capture Inbox",
                        value = "$unprocessedCaptures",
                        detail = "${uiState.captures.size} total notes",
                        icon = Icons.Rounded.Bolt,
                        accentColor = SkyBright,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("stat_captures"),
                        onClick = { onNavigate(NorthstarDestination.CAPTURE) },
                    )
                }
            }
        }

        if (isLoadingAny) {
            item { LoadingStatePanel() }
        } else {
            // 3. Priority Tasks
            item {
                SectionHeader(
                    title = "Priority Tasks",
                    subtitle = "Highest-leverage open actions",
                    actionLabel = "All Tasks",
                    actionTag = "dashboard_view_tasks",
                    onAction = { onNavigate(NorthstarDestination.TASKS) },
                )
            }

            item {
                if (priorityTasks.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Outlined.CheckCircle,
                        title = "No open tasks yet",
                        description = "Add your most important academic, career, or venture actions to start executing.",
                        actionLabel = "Create First Task",
                        actionTag = "dashboard_empty_add_task",
                        onAction = { onNavigate(NorthstarDestination.TASKS) },
                    )
                } else {
                    NorthstarCard(contentPadding = PaddingValues(12.dp)) {
                        priorityTasks.forEachIndexed { idx, task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate(NorthstarDestination.TASKS) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                IconButton(
                                    onClick = { onToggleTaskStatus(task) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("dashboard_task_toggle_${task.id}"),
                                ) {
                                    Icon(
                                        imageVector = if (task.statusEnum == TaskStatus.DONE) {
                                            Icons.Rounded.CheckCircle
                                        } else {
                                            Icons.Outlined.CheckCircle
                                        },
                                        contentDescription = "Cycle task status",
                                        tint = when (task.priorityEnum) {
                                            TaskPriority.CRITICAL -> CoralAlert
                                            TaskPriority.HIGH -> GoldAccent
                                            else -> SkyBright
                                        },
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = task.category,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        if (task.dueDate.isNotBlank()) {
                                            val delta = DateUtils.daysBetween(today, task.dueDate)
                                            Text(
                                                text = "• ${DateUtils.relativeDateLabel(task.dueDate, today)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (delta != null && delta < 0) CoralAlert else GoldAccent,
                                            )
                                        }
                                    }
                                }
                                PriorityBadge(priority = task.priorityEnum)
                            }
                            if (idx < priorityTasks.lastIndex) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(MaterialTheme.colorScheme.outlineVariant),
                                )
                            }
                        }
                    }
                }
            }

            // 4. Upcoming Deadlines
            item {
                SectionHeader(
                    title = "Upcoming Deadlines",
                    subtitle = "Recorded due dates from your tasks",
                    actionLabel = "Daily Plan",
                    actionTag = "dashboard_view_planner",
                    onAction = { onNavigate(NorthstarDestination.PLANNER) },
                )
            }

            item {
                if (upcomingDeadlines.isEmpty()) {
                    NorthstarCard(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CalendarToday,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "No dated deadlines recorded yet. Set a due date on any task to track it here.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        upcomingDeadlines.forEach { task ->
                            val delta = DateUtils.daysBetween(today, task.dueDate)
                            val isOverdue = delta != null && delta < 0
                            NorthstarCard(
                                accentBorder = if (isOverdue) CoralAlert.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
                                onClick = { onNavigate(NorthstarDestination.TASKS) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = "${task.dueDate} • ${task.category}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    StatusPill(
                                        label = DateUtils.relativeDateLabel(task.dueDate, today),
                                        containerColor = if (isOverdue) CoralContainer else SkyContainer,
                                        contentColor = if (isOverdue) CoralAlert else SkyBright,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Goals & Projects Progress
            item {
                SectionHeader(
                    title = "Goals & Active Projects",
                    subtitle = "Long-range progress & milestones",
                    actionLabel = "Goals",
                    actionTag = "dashboard_view_goals",
                    onAction = { onNavigate(NorthstarDestination.GOALS) },
                )
            }

            item {
                if (activeGoals.isEmpty() && activeProjects.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Flag,
                        title = "Chart your milestones",
                        description = "Define measurable goals or create a project workspace to track real progress.",
                        actionLabel = "Add a Goal",
                        actionTag = "dashboard_empty_add_goal",
                        onAction = { onNavigate(NorthstarDestination.GOALS) },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        activeGoals.forEach { goal ->
                            NorthstarCard(onClick = { onNavigate(NorthstarDestination.GOALS) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${goal.currentValue}/${goal.targetValue} ${goal.unit}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GoldAccent,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { goal.progressFraction },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = GoldAccent,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    DomainTagChip(domain = goal.domain)
                                    Text(
                                        text = "${goal.completedMilestones.size}/${goal.milestones.size} milestones • ${goal.habitStreakDays}d streak",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        activeProjects.forEach { project ->
                            NorthstarCard(onClick = { onNavigate(NorthstarDestination.PROJECTS) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = SkyBright,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = project.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Text(
                                        text = "${project.progressPercent}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = SkyBright,
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { project.progressPercent / 100f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                    color = SkyBright,
                                    trackColor = MaterialTheme.colorScheme.outlineVariant,
                                )
                                if (project.nextAction.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            tint = GoldAccent,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "Next: ${project.nextAction}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
