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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.model.NorthstarDomains
import com.example.data.model.ProjectItem
import com.example.data.model.ProjectStatus
import com.example.data.model.TaskStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.DomainTagChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.NorthstarCard
import com.example.ui.components.StatusPill
import com.example.ui.state.DataLoadState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import kotlin.math.roundToInt

@Composable
fun ProjectsScreen(
    uiState: NorthstarUiState,
    onSaveProject: (ProjectItem, () -> Unit) -> Unit,
    onUpdateProgress: (ProjectItem, Int) -> Unit,
    onDeleteProject: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var statusFilter by remember { mutableStateOf<ProjectStatus?>(null) }
    var editingProject by remember { mutableStateOf<ProjectItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<ProjectItem?>(null) }

    val filtered = remember(uiState.projects, statusFilter) {
        uiState.projects.filter { statusFilter == null || it.statusEnum == statusFilter }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("projects_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FilterChip(
                        selected = statusFilter == null,
                        onClick = { statusFilter = null },
                        label = { Text("All") },
                    )
                    ProjectStatus.entries.forEach { st ->
                        FilterChip(
                            selected = statusFilter == st,
                            onClick = { statusFilter = if (statusFilter == st) null else st },
                            label = { Text(st.label) },
                        )
                    }
                }
            }

            when (val load = uiState.projectsLoad) {
                is DataLoadState.Loading -> item { LoadingStatePanel("Loading projects...") }
                is DataLoadState.Error -> item { ErrorStateBanner(message = load.message) }
                is DataLoadState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Folder,
                                title = "No projects yet",
                                description = "Organize theses, career initiatives, ventures, or applications into dedicated project containers.",
                                actionLabel = "Create Project",
                                actionTag = "empty_add_project_button",
                                onAction = {
                                    editingProject = null
                                    showEditor = true
                                },
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { project ->
                            val linkedTasks = uiState.tasks.filter { it.projectId == project.id }
                            val doneTasks = linkedTasks.count { it.statusEnum == TaskStatus.DONE }
                            ProjectCard(
                                project = project,
                                totalLinkedTasks = linkedTasks.size,
                                completedLinkedTasks = doneTasks,
                                onStepProgress = { delta ->
                                    onUpdateProgress(project, project.progressPercent + delta)
                                },
                                onEdit = {
                                    editingProject = project
                                    showEditor = true
                                },
                                onDelete = { pendingDelete = project },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingProject = null
                showEditor = true
            },
            containerColor = SkyBright,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_project_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create project")
        }
    }

    if (showEditor) {
        ProjectEditorDialog(
            existing = editingProject,
            onDismiss = { showEditor = false },
            onSave = { draft -> onSaveProject(draft) { showEditor = false } },
        )
    }

    pendingDelete?.let { project ->
        ConfirmDeleteDialog(
            title = "Delete Project",
            message = "Delete \"${project.name}\"? Tasks linked to this project will remain in your task manager.",
            onConfirm = {
                onDeleteProject(project.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun ProjectCard(
    project: ProjectItem,
    totalLinkedTasks: Int,
    completedLinkedTasks: Int,
    onStepProgress: (Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val (statusBg, statusFg) = when (project.statusEnum) {
        ProjectStatus.ACTIVE -> SkyContainer to SkyBright
        ProjectStatus.ON_HOLD -> GoldContainer to GoldAccent
        ProjectStatus.COMPLETED -> EmeraldContainer to EmeraldOk
        ProjectStatus.ARCHIVED -> NavyElevated to MaterialTheme.colorScheme.onSurfaceVariant
    }

    NorthstarCard(
        onClick = onEdit,
        modifier = Modifier.testTag("project_card_${project.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = project.name,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(project.statusEnum.label, statusBg, statusFg)
                    DomainTagChip(project.domain)
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edit project",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_project_${project.id}"),
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete project",
                        tint = CoralAlert,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (project.summary.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = project.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "PROGRESS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${project.progressPercent}%",
                style = MaterialTheme.typography.labelMedium,
                color = SkyBright,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { project.progressPercent / 100f },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (project.progressPercent >= 100) EmeraldOk else SkyBright,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = "$completedLinkedTasks/$totalLinkedTasks linked tasks done",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (project.targetDate.isNotBlank()) {
                    Text(
                        text = "Target: ${project.targetDate}",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onStepProgress(-10) },
                    enabled = project.progressPercent > 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("-10%")
                }
                OutlinedButton(
                    onClick = { onStepProgress(10) },
                    enabled = project.progressPercent < 100,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("+10%")
                }
            }
        }

        if (project.nextAction.isNotBlank()) {
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(15.dp),
                )
                Text(
                    text = "Next action: ${project.nextAction}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProjectEditorDialog(
    existing: ProjectItem?,
    onDismiss: () -> Unit,
    onSave: (ProjectItem) -> Unit,
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var summary by remember { mutableStateOf(existing?.summary.orEmpty()) }
    var domain by remember { mutableStateOf(existing?.domain?.ifBlank { "General" } ?: "General") }
    var status by remember { mutableStateOf(existing?.statusEnum ?: ProjectStatus.ACTIVE) }
    var targetDate by remember { mutableStateOf(existing?.targetDate.orEmpty()) }
    var progress by remember { mutableFloatStateOf((existing?.progressPercent ?: 0).toFloat()) }
    var nextAction by remember { mutableStateOf(existing?.nextAction.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (existing == null) "New Project" else "Edit Project") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(120) },
                    label = { Text("Project Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("project_name_input"),
                )
                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it.take(1000) },
                    label = { Text("Scope / Objective") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Domain", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    NorthstarDomains.defaults.forEach { d ->
                        FilterChip(
                            selected = domain == d,
                            onClick = { domain = d },
                            label = { Text(d) },
                        )
                    }
                }
                Text("Status", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProjectStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = { status = st },
                            label = { Text(st.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it.take(20) },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    placeholder = { Text(DateUtils.shiftIsoDate(DateUtils.todayIso(), 30)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nextAction,
                    onValueChange = { nextAction = it.take(200) },
                    label = { Text("Immediate Next Action") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Progress", style = MaterialTheme.typography.labelLarge)
                    Text("${progress.roundToInt()}%", style = MaterialTheme.typography.labelMedium, color = SkyBright)
                }
                Slider(
                    value = progress,
                    onValueChange = { progress = it },
                    valueRange = 0f..100f,
                    steps = 19,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sanitizedDate = if (targetDate.isBlank() || DateUtils.isValidIsoDate(targetDate.trim())) {
                        targetDate.trim()
                    } else {
                        ""
                    }
                    onSave(
                        ProjectItem(
                            id = existing?.id.orEmpty(),
                            name = name.trim(),
                            summary = summary.trim(),
                            domain = domain,
                            status = status.name,
                            targetDate = sanitizedDate,
                            progressPercent = progress.roundToInt(),
                            nextAction = nextAction.trim(),
                        ),
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_project_button"),
            ) {
                Text(if (existing == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
