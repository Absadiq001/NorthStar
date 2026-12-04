package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.model.GoalItem
import com.example.data.model.NorthstarDomains
import com.example.data.model.ProjectItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskRecurrence
import com.example.data.model.TaskStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DomainTagChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.NorthstarCard
import com.example.ui.components.PriorityBadge
import com.example.ui.components.TaskStatusBadge
import com.example.ui.state.DataLoadState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.SkyBright

private enum class TaskFilterTab(val label: String) {
    OPEN("Open"),
    ALL("All"),
    IN_PROGRESS("In Progress"),
    BLOCKED("Blocked"),
    DONE("Done"),
}

@Composable
fun TasksScreen(
    uiState: NorthstarUiState,
    onSaveTask: (TaskItem, () -> Unit) -> Unit,
    onCycleStatus: (TaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var selectedTab by remember { mutableStateOf(TaskFilterTab.OPEN) }
    var selectedPriority by remember { mutableStateOf<TaskPriority?>(null) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<TaskItem?>(null) }

    val today = DateUtils.todayIso()
    val filteredTasks = remember(uiState.tasks, selectedTab, selectedPriority) {
        uiState.tasks.filter { task ->
            val statusMatches = when (selectedTab) {
                TaskFilterTab.OPEN -> task.statusEnum != TaskStatus.DONE
                TaskFilterTab.ALL -> true
                TaskFilterTab.IN_PROGRESS -> task.statusEnum == TaskStatus.IN_PROGRESS
                TaskFilterTab.BLOCKED -> task.statusEnum == TaskStatus.BLOCKED
                TaskFilterTab.DONE -> task.statusEnum == TaskStatus.DONE
            }
            val priorityMatches = selectedPriority == null || task.priorityEnum == selectedPriority
            statusMatches && priorityMatches
        }
    }

    val projectNames = remember(uiState.projects) {
        uiState.projects.associate { it.id to it.name }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("tasks_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Status Filter Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TaskFilterTab.entries.forEach { tab ->
                        FilterChip(
                            selected = selectedTab == tab,
                            onClick = { selectedTab = tab },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("task_filter_${tab.name.lowercase()}"),
                        )
                    }
                }
            }

            // Priority Filter Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = selectedPriority == null,
                        onClick = { selectedPriority = null },
                        label = { Text("All Priorities") },
                    )
                    TaskPriority.entries.forEach { priority ->
                        FilterChip(
                            selected = selectedPriority == priority,
                            onClick = {
                                selectedPriority = if (selectedPriority == priority) null else priority
                            },
                            label = { Text(priority.label) },
                        )
                    }
                }
            }

            when (val load = uiState.tasksLoad) {
                is DataLoadState.Loading -> item { LoadingStatePanel("Loading tasks...") }
                is DataLoadState.Error -> item { ErrorStateBanner(message = load.message) }
                is DataLoadState.Success -> {
                    if (filteredTasks.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.TaskAlt,
                                title = if (uiState.tasks.isEmpty()) "Your task queue is clear" else "No matching tasks",
                                description = if (uiState.tasks.isEmpty()) {
                                    "Capture deliverables, deadlines, and recurring routines with full priority control."
                                } else {
                                    "Try clearing your status or priority filters, or add a new task."
                                },
                                actionLabel = "Add Task",
                                actionTag = "empty_add_task_button",
                                onAction = {
                                    editingTask = null
                                    showEditor = true
                                },
                            )
                        }
                    } else {
                        items(filteredTasks, key = { it.id }) { task ->
                            TaskRowCard(
                                task = task,
                                todayIso = today,
                                linkedProjectName = projectNames[task.projectId],
                                onCycleStatus = { onCycleStatus(task) },
                                onEdit = {
                                    editingTask = task
                                    showEditor = true
                                },
                                onDelete = { pendingDelete = task },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingTask = null
                showEditor = true
            },
            containerColor = SkyBright,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_task_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create task")
        }
    }

    if (showEditor) {
        TaskEditorDialog(
            existing = editingTask,
            projects = uiState.projects,
            goals = uiState.goals,
            onDismiss = { showEditor = false },
            onSave = { draft ->
                onSaveTask(draft) { showEditor = false }
            },
        )
    }

    pendingDelete?.let { task ->
        ConfirmDeleteDialog(
            title = "Delete Task",
            message = "Permanently remove \"${task.title}\" from your Northstar workspace?",
            onConfirm = {
                onDeleteTask(task.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun TaskRowCard(
    task: TaskItem,
    todayIso: String,
    linkedProjectName: String?,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val isDone = task.statusEnum == TaskStatus.DONE
    val dueDelta = DateUtils.daysBetween(todayIso, task.dueDate)
    val isOverdue = !isDone && dueDelta != null && dueDelta < 0

    NorthstarCard(
        accentBorder = if (isOverdue) CoralAlert.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        onClick = onEdit,
        modifier = Modifier.testTag("task_card_${task.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            IconButton(
                onClick = onCycleStatus,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("task_status_toggle_${task.id}"),
            ) {
                Icon(
                    imageVector = if (isDone) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = "Cycle status for ${task.title}",
                    tint = if (isDone) EmeraldOk else SkyBright,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (isDone) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (task.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = task.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PriorityBadge(priority = task.priorityEnum)
                    TaskStatusBadge(status = task.statusEnum)
                    DomainTagChip(domain = task.category)
                    if (task.recurrenceEnum != TaskRecurrence.NONE) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = "Recurring",
                                tint = GoldAccent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = task.recurrenceEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldAccent,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (task.dueDate.isNotBlank()) {
                            Text(
                                text = "${DateUtils.relativeDateLabel(task.dueDate, todayIso)} (${task.dueDate})",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) CoralAlert else GoldAccent,
                            )
                        }
                        if (task.estimatedMinutes > 0) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = DateUtils.formatDuration(task.estimatedMinutes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (!linkedProjectName.isNullOrBlank()) {
                            Text(
                                text = "• $linkedProjectName",
                                style = MaterialTheme.typography.labelSmall,
                                color = SkyBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Row {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = "Edit task",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("delete_task_${task.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = "Delete task",
                                tint = CoralAlert,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskEditorDialog(
    existing: TaskItem?,
    projects: List<ProjectItem>,
    goals: List<GoalItem>,
    onDismiss: () -> Unit,
    onSave: (TaskItem) -> Unit,
) {
    val today = DateUtils.todayIso()
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var priority by remember { mutableStateOf(existing?.priorityEnum ?: TaskPriority.MEDIUM) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: TaskStatus.TODO) }
    var category by remember { mutableStateOf(existing?.category?.ifBlank { "General" } ?: "General") }
    var dueDate by remember { mutableStateOf(existing?.dueDate.orEmpty()) }
    var recurrence by remember { mutableStateOf(existing?.recurrenceEnum ?: TaskRecurrence.NONE) }
    var estimatedMinutes by remember { mutableIntStateOf(existing?.estimatedMinutes ?: 45) }
    var projectId by remember { mutableStateOf(existing?.projectId.orEmpty()) }
    var goalId by remember { mutableStateOf(existing?.goalId.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = if (existing == null) "New Task" else "Edit Task",
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(160) },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("task_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text("Notes / Details") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text("Priority", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskPriority.entries.forEach { p ->
                        FilterChip(
                            selected = priority == p,
                            onClick = { priority = p },
                            label = { Text(p.label) },
                        )
                    }
                }

                Text("Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskStatus.entries.forEach { s ->
                        FilterChip(
                            selected = status == s,
                            onClick = { status = s },
                            label = { Text(s.label) },
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NorthstarDomains.defaults.forEach { dom ->
                        FilterChip(
                            selected = category == dom,
                            onClick = { category = dom },
                            label = { Text(dom) },
                        )
                    }
                }

                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it.take(20) },
                    label = { Text("Deadline (YYYY-MM-DD)") },
                    placeholder = { Text(today) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TextButton(onClick = { dueDate = today }) { Text("Today") }
                    TextButton(onClick = { dueDate = DateUtils.shiftIsoDate(today, 1) }) { Text("Tomorrow") }
                    TextButton(onClick = { dueDate = DateUtils.shiftIsoDate(today, 7) }) { Text("+7d") }
                    if (dueDate.isNotBlank()) {
                        TextButton(onClick = { dueDate = "" }) { Text("Clear") }
                    }
                }

                Text("Recurrence", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TaskRecurrence.entries.forEach { r ->
                        FilterChip(
                            selected = recurrence == r,
                            onClick = { recurrence = r },
                            label = { Text(r.label) },
                        )
                    }
                }

                Text("Estimated Effort", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(15, 30, 45, 60, 90, 120).forEach { mins ->
                        FilterChip(
                            selected = estimatedMinutes == mins,
                            onClick = { estimatedMinutes = mins },
                            label = { Text(DateUtils.formatDuration(mins)) },
                        )
                    }
                }

                if (projects.isNotEmpty()) {
                    Text("Link to Project", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = projectId.isBlank(),
                            onClick = { projectId = "" },
                            label = { Text("None") },
                        )
                        projects.take(6).forEach { p ->
                            FilterChip(
                                selected = projectId == p.id,
                                onClick = { projectId = p.id },
                                label = { Text(p.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }

                if (goals.isNotEmpty()) {
                    Text("Link to Goal", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(
                            selected = goalId.isBlank(),
                            onClick = { goalId = "" },
                            label = { Text("None") },
                        )
                        goals.take(6).forEach { g ->
                            FilterChip(
                                selected = goalId == g.id,
                                onClick = { goalId = g.id },
                                label = { Text(g.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sanitizedDate = if (dueDate.isBlank() || DateUtils.isValidIsoDate(dueDate.trim())) {
                        dueDate.trim()
                    } else {
                        ""
                    }
                    onSave(
                        TaskItem(
                            id = existing?.id.orEmpty(),
                            title = title.trim(),
                            description = description.trim(),
                            priority = priority.name,
                            status = status.name,
                            category = category,
                            dueDate = sanitizedDate,
                            recurrence = recurrence.name,
                            projectId = projectId,
                            goalId = goalId,
                            estimatedMinutes = estimatedMinutes,
                        ),
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_task_button"),
            ) {
                Text(if (existing == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
