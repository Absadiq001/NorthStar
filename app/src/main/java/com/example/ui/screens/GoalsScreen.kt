package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.model.GoalHorizon
import com.example.data.model.GoalItem
import com.example.data.model.GoalStatus
import com.example.data.model.NorthstarDomains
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

@Composable
fun GoalsScreen(
    uiState: NorthstarUiState,
    onSaveGoal: (GoalItem, () -> Unit) -> Unit,
    onIncrementProgress: (GoalItem, Int) -> Unit,
    onToggleMilestone: (GoalItem, String) -> Unit,
    onCheckInHabit: (GoalItem) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var horizonFilter by remember { mutableStateOf<GoalHorizon?>(null) }
    var editingGoal by remember { mutableStateOf<GoalItem?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<GoalItem?>(null) }

    val today = DateUtils.todayIso()
    val filtered = remember(uiState.goals, horizonFilter) {
        uiState.goals.filter { horizonFilter == null || it.horizonEnum == horizonFilter }
    }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("goals_list"),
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
                        selected = horizonFilter == null,
                        onClick = { horizonFilter = null },
                        label = { Text("All Horizons") },
                    )
                    GoalHorizon.entries.forEach { horizon ->
                        FilterChip(
                            selected = horizonFilter == horizon,
                            onClick = { horizonFilter = if (horizonFilter == horizon) null else horizon },
                            label = { Text(horizon.label) },
                        )
                    }
                }
            }

            when (val load = uiState.goalsLoad) {
                is DataLoadState.Loading -> item { LoadingStatePanel("Loading goals & habits...") }
                is DataLoadState.Error -> item { ErrorStateBanner(message = load.message) }
                is DataLoadState.Success -> {
                    if (filtered.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Flag,
                                title = "Define your North Star goals",
                                description = "Track measurable outcomes, break them into concrete milestones, and build daily habit streaks.",
                                actionLabel = "Create Goal",
                                actionTag = "empty_add_goal_button",
                                onAction = {
                                    editingGoal = null
                                    showEditor = true
                                },
                            )
                        }
                    } else {
                        items(filtered, key = { it.id }) { goal ->
                            GoalCard(
                                goal = goal,
                                todayIso = today,
                                onIncrement = { delta -> onIncrementProgress(goal, delta) },
                                onToggleMilestone = { m -> onToggleMilestone(goal, m) },
                                onCheckIn = { onCheckInHabit(goal) },
                                onEdit = {
                                    editingGoal = goal
                                    showEditor = true
                                },
                                onDelete = { pendingDelete = goal },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingGoal = null
                showEditor = true
            },
            containerColor = GoldAccent,
            contentColor = MaterialTheme.colorScheme.onTertiary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_goal_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Create goal")
        }
    }

    if (showEditor) {
        GoalEditorDialog(
            existing = editingGoal,
            onDismiss = { showEditor = false },
            onSave = { draft -> onSaveGoal(draft) { showEditor = false } },
        )
    }

    pendingDelete?.let { goal ->
        ConfirmDeleteDialog(
            title = "Delete Goal",
            message = "Remove \"${goal.title}\" and its milestone history?",
            onConfirm = {
                onDeleteGoal(goal.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun GoalCard(
    goal: GoalItem,
    todayIso: String,
    onIncrement: (Int) -> Unit,
    onToggleMilestone: (String) -> Unit,
    onCheckIn: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val checkedInToday = goal.lastCheckInDate == todayIso
    val (stBg, stFg) = when (goal.statusEnum) {
        GoalStatus.ACTIVE -> SkyContainer to SkyBright
        GoalStatus.ACHIEVED -> EmeraldContainer to EmeraldOk
        GoalStatus.PAUSED -> NavyElevated to MaterialTheme.colorScheme.onSurfaceVariant
    }

    NorthstarCard(
        accentBorder = if (goal.statusEnum == GoalStatus.ACHIEVED) EmeraldOk.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
        modifier = Modifier.testTag("goal_card_${goal.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    StatusPill(goal.horizonEnum.label, GoldContainer, GoldAccent)
                    StatusPill(goal.statusEnum.label, stBg, stFg)
                    DomainTagChip(goal.domain)
                }
            }
            Row {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edit goal",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("delete_goal_${goal.id}"),
                ) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete goal",
                        tint = CoralAlert,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }

        if (goal.description.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = goal.description,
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
                text = "${goal.currentValue} / ${goal.targetValue} ${goal.unit}",
                style = MaterialTheme.typography.titleSmall,
                color = GoldAccent,
            )
            Text(
                text = "${(goal.progressFraction * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(6.dp))
        LinearProgressIndicator(
            progress = { goal.progressFraction },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = if (goal.statusEnum == GoalStatus.ACHIEVED) EmeraldOk else GoldAccent,
            trackColor = MaterialTheme.colorScheme.outlineVariant,
        )

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onIncrement(-1) },
                    enabled = goal.currentValue > 0,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text("-1")
                }
                OutlinedButton(
                    onClick = { onIncrement(1) },
                    enabled = goal.currentValue < goal.targetValue,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("goal_increment_${goal.id}"),
                ) {
                    Text("+1 ${goal.unit.take(8)}")
                }
            }

            Button(
                onClick = onCheckIn,
                enabled = !checkedInToday,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (checkedInToday) EmeraldContainer else GoldContainer,
                    contentColor = if (checkedInToday) EmeraldOk else GoldAccent,
                    disabledContainerColor = EmeraldContainer,
                    disabledContentColor = EmeraldOk,
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("goal_checkin_${goal.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(4.dp))
                Text(if (checkedInToday) "Checked (${goal.habitStreakDays}d)" else "Habit (${goal.habitStreakDays}d)")
            }
        }

        if (goal.milestones.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "MILESTONES (${goal.completedMilestones.size}/${goal.milestones.size})",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                goal.milestones.forEach { milestone ->
                    val done = milestone in goal.completedMilestones
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onToggleMilestone(milestone) }
                            .padding(vertical = 6.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (done) Icons.Rounded.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                            contentDescription = "Toggle milestone $milestone",
                            tint = if (done) EmeraldOk else SkyBright,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = milestone,
                            style = MaterialTheme.typography.bodySmall.copy(
                                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            ),
                            color = if (done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GoalEditorDialog(
    existing: GoalItem?,
    onDismiss: () -> Unit,
    onSave: (GoalItem) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var domain by remember { mutableStateOf(existing?.domain?.ifBlank { "General" } ?: "General") }
    var horizon by remember { mutableStateOf(existing?.horizonEnum ?: GoalHorizon.QUARTERLY) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: GoalStatus.ACTIVE) }
    var targetDate by remember { mutableStateOf(existing?.targetDate.orEmpty()) }
    var targetValueText by remember { mutableStateOf((existing?.targetValue ?: 10).toString()) }
    var currentValueText by remember { mutableStateOf((existing?.currentValue ?: 0).toString()) }
    var unit by remember { mutableStateOf(existing?.unit?.ifBlank { "milestones" } ?: "milestones") }
    var milestonesText by remember {
        mutableStateOf(existing?.milestones?.joinToString("\n").orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (existing == null) "New Goal / Habit" else "Edit Goal") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Goal Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("goal_title_input"),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(800) },
                    label = { Text("Why this matters") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Horizon", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GoalHorizon.entries.forEach { h ->
                        FilterChip(
                            selected = horizon == h,
                            onClick = { horizon = h },
                            label = { Text(h.label) },
                        )
                    }
                }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentValueText,
                        onValueChange = { currentValueText = it.filter(Char::isDigit).take(6) },
                        label = { Text("Current") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = targetValueText,
                        onValueChange = { targetValueText = it.filter(Char::isDigit).take(6) },
                        label = { Text("Target *") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it.take(30) },
                        label = { Text("Unit") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = targetDate,
                    onValueChange = { targetDate = it.take(20) },
                    label = { Text("Target Date (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = milestonesText,
                    onValueChange = { milestonesText = it },
                    label = { Text("Milestones (one per line)") },
                    placeholder = { Text("Complete literature review\nSubmit draft to advisor") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsedTarget = (targetValueText.toIntOrNull() ?: 1).coerceIn(1, 100000)
                    val parsedCurrent = (currentValueText.toIntOrNull() ?: 0).coerceIn(0, 100000)
                    val parsedMilestones = milestonesText.lines()
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .take(20)
                    val preservedCompleted = existing?.completedMilestones
                        ?.filter { it in parsedMilestones }
                        .orEmpty()
                    val sanitizedDate = if (targetDate.isBlank() || DateUtils.isValidIsoDate(targetDate.trim())) {
                        targetDate.trim()
                    } else {
                        ""
                    }
                    onSave(
                        GoalItem(
                            id = existing?.id.orEmpty(),
                            title = title.trim(),
                            description = description.trim(),
                            domain = domain,
                            horizon = horizon.name,
                            status = status.name,
                            targetDate = sanitizedDate,
                            targetValue = parsedTarget,
                            currentValue = parsedCurrent,
                            unit = unit.trim().ifEmpty { "units" },
                            milestones = parsedMilestones,
                            completedMilestones = preservedCompleted,
                            habitStreakDays = existing?.habitStreakDays ?: 0,
                            lastCheckInDate = existing?.lastCheckInDate.orEmpty(),
                        ),
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_goal_button"),
            ) {
                Text(if (existing == null) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
