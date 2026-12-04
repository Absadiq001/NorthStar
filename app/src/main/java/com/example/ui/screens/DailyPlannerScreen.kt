package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.model.BlockType
import com.example.data.model.PlannerBlock
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ErrorStateBanner
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.NorthstarCard
import com.example.ui.components.StatusPill
import com.example.ui.components.WarningPill
import com.example.ui.state.DataLoadState
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.NavySurface
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer

@Composable
fun DailyPlannerScreen(
    uiState: NorthstarUiState,
    onSelectDate: (String) -> Unit,
    onShiftDate: (Int) -> Unit,
    onSaveBlock: (PlannerBlock, () -> Unit) -> Unit,
    onToggleBlock: (PlannerBlock) -> Unit,
    onDeleteBlock: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedDate = uiState.selectedPlannerDate
    val today = DateUtils.todayIso()
    val weekDates = remember(selectedDate) { DateUtils.weekDatesAround(selectedDate) }
    val dayBlocks = remember(uiState.plannerBlocks, selectedDate) {
        uiState.plannerBlocks.filter { it.date == selectedDate }.sortedBy { it.startMinutes }
    }
    val scheduledMinutes = dayBlocks.sumOf { it.durationMinutes }
    val completedMinutes = dayBlocks.filter { it.completed }.sumOf { it.durationMinutes }
    val capacityMinutes = (uiState.profile?.dailyFocusHours ?: 6) * 60
    val utilization = if (capacityMinutes <= 0) 0f else (scheduledMinutes.toFloat() / capacityMinutes.toFloat())
    val overCapacity = scheduledMinutes > capacityMinutes

    var editingBlock by remember { mutableStateOf<PlannerBlock?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<PlannerBlock?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("planner_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Date Switcher & Week Strip
            item {
                NorthstarCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(
                            onClick = { onShiftDate(-1) },
                            modifier = Modifier.size(48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Previous day")
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = DateUtils.formatReadableDate(selectedDate),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (selectedDate == today) "TODAY • $selectedDate" else selectedDate,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedDate == today) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (selectedDate != today) {
                                TextButton(onClick = { onSelectDate(today) }) { Text("Today") }
                            }
                            IconButton(
                                onClick = { onShiftDate(1) },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Next day")
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        weekDates.forEach { iso ->
                            val isSelected = iso == selectedDate
                            val count = uiState.plannerBlocks.count { it.date == iso }
                            Surface(
                                color = if (isSelected) SkyContainer else NavyElevated,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) SkyBright else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectDate(iso) },
                            ) {
                                Column(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                ) {
                                    Text(
                                        text = DateUtils.shortWeekday(iso).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isSelected) SkyBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = DateUtils.dayOfMonth(iso),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = if (count > 0) "${count}b" else "·",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (count > 0) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Realistic Focus Capacity Card
            item {
                NorthstarCard(
                    accentBorder = if (overCapacity) AmberWarn.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "DAILY FOCUS LOAD",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "${DateUtils.formatDuration(scheduledMinutes)} scheduled / ${DateUtils.formatDuration(capacityMinutes)} target",
                                style = MaterialTheme.typography.titleSmall,
                                color = if (overCapacity) AmberWarn else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        if (overCapacity) {
                            WarningPill("Over budget")
                        } else {
                            Text(
                                text = "${DateUtils.formatDuration(completedMinutes)} done",
                                style = MaterialTheme.typography.labelMedium,
                                color = EmeraldOk,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(
                        progress = { utilization.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = if (overCapacity) AmberWarn else SkyBright,
                        trackColor = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
            }

            when (val load = uiState.blocksLoad) {
                is DataLoadState.Loading -> item { LoadingStatePanel("Loading schedule...") }
                is DataLoadState.Error -> item { ErrorStateBanner(message = load.message) }
                is DataLoadState.Success -> {
                    if (dayBlocks.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.CalendarToday,
                                title = "No time blocks on ${DateUtils.formatReadableDate(selectedDate)}",
                                description = "Build a realistic day by slotting deep work, research, meetings, and recovery blocks.",
                                actionLabel = "Schedule Block",
                                actionTag = "empty_add_block_button",
                                onAction = {
                                    editingBlock = null
                                    showEditor = true
                                },
                            )
                        }
                    } else {
                        itemsIndexed(dayBlocks, key = { _, b -> b.id }) { idx, block ->
                            val hasConflict = idx > 0 && dayBlocks[idx - 1].endMinutes > block.startMinutes
                            PlannerBlockCard(
                                block = block,
                                hasOverlap = hasConflict,
                                onToggleComplete = { onToggleBlock(block) },
                                onEdit = {
                                    editingBlock = block
                                    showEditor = true
                                },
                                onDelete = { pendingDelete = block },
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingBlock = null
                showEditor = true
            },
            containerColor = SkyBright,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_block_fab"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add time block")
        }
    }

    if (showEditor) {
        PlannerBlockEditorDialog(
            selectedDate = selectedDate,
            existing = editingBlock,
            openTasks = uiState.tasks.filter { it.statusEnum != TaskStatus.DONE },
            onDismiss = { showEditor = false },
            onSave = { draft -> onSaveBlock(draft) { showEditor = false } },
        )
    }

    pendingDelete?.let { block ->
        ConfirmDeleteDialog(
            title = "Remove Time Block",
            message = "Delete \"${block.title}\" (${DateUtils.formatTimeRange(block.startMinutes, block.durationMinutes)})?",
            onConfirm = {
                onDeleteBlock(block.id)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null },
        )
    }
}

@Composable
private fun PlannerBlockCard(
    block: PlannerBlock,
    hasOverlap: Boolean,
    onToggleComplete: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val (typeBg, typeFg) = when (block.blockTypeEnum) {
        BlockType.DEEP_WORK -> SkyContainer to SkyBright
        BlockType.RESEARCH -> GoldContainer to GoldAccent
        BlockType.HABIT -> EmeraldContainer to EmeraldOk
        BlockType.RECOVERY -> EmeraldContainer to EmeraldOk
        else -> NavyElevated to MaterialTheme.colorScheme.onSurfaceVariant
    }

    NorthstarCard(
        accentBorder = when {
            hasOverlap -> AmberWarn.copy(alpha = 0.6f)
            block.completed -> EmeraldOk.copy(alpha = 0.45f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        containerColor = if (block.completed) NavySurface.copy(alpha = 0.8f) else NavySurface,
        onClick = onEdit,
        modifier = Modifier.testTag("planner_block_${block.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = onToggleComplete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("toggle_block_${block.id}"),
            ) {
                Icon(
                    imageVector = if (block.completed) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                    contentDescription = "Toggle block completion",
                    tint = if (block.completed) EmeraldOk else SkyBright,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = DateUtils.formatTimeRange(block.startMinutes, block.durationMinutes),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = GoldAccent,
                    )
                    StatusPill(block.blockTypeEnum.label, typeBg, typeFg)
                    if (hasOverlap) {
                        WarningPill("Overlap")
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = block.title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (block.completed) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (block.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (block.notes.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = block.notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = DateUtils.formatDuration(block.durationMinutes),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column {
                IconButton(onClick = onEdit, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Edit,
                        contentDescription = "Edit block",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Delete block",
                        tint = CoralAlert,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlannerBlockEditorDialog(
    selectedDate: String,
    existing: PlannerBlock?,
    openTasks: List<TaskItem>,
    onDismiss: () -> Unit,
    onSave: (PlannerBlock) -> Unit,
) {
    var title by remember { mutableStateOf(existing?.title.orEmpty()) }
    var startMinutes by remember { mutableIntStateOf(existing?.startMinutes ?: 540) }
    var durationMinutes by remember { mutableIntStateOf(existing?.durationMinutes ?: 60) }
    var blockType by remember { mutableStateOf(existing?.blockTypeEnum ?: BlockType.DEEP_WORK) }
    var linkedTaskId by remember { mutableStateOf(existing?.linkedTaskId.orEmpty()) }
    var notes by remember { mutableStateOf(existing?.notes.orEmpty()) }

    val startOptions = listOf(
        360 to "06:00",
        420 to "07:00",
        480 to "08:00",
        540 to "09:00",
        600 to "10:00",
        660 to "11:00",
        720 to "12:00",
        780 to "13:00",
        840 to "14:00",
        900 to "15:00",
        960 to "16:00",
        1020 to "17:00",
        1080 to "18:00",
        1140 to "19:00",
        1200 to "20:00",
        1260 to "21:00",
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(if (existing == null) "Schedule Time Block" else "Edit Time Block") },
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
                    label = { Text("Block Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("block_title_input"),
                )

                if (openTasks.isNotEmpty()) {
                    Text("Slot an Open Task (Optional)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        openTasks.take(8).forEach { task ->
                            FilterChip(
                                selected = linkedTaskId == task.id,
                                onClick = {
                                    linkedTaskId = task.id
                                    if (title.isBlank()) title = task.title
                                    if (task.estimatedMinutes in 15..240) {
                                        durationMinutes = task.estimatedMinutes
                                    }
                                },
                                label = {
                                    Text(task.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                },
                            )
                        }
                    }
                }

                Text("Start Time", style = MaterialTheme.typography.labelLarge)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    startOptions.forEach { (mins, label) ->
                        FilterChip(
                            selected = startMinutes == mins,
                            onClick = { startMinutes = mins },
                            label = { Text(label) },
                        )
                    }
                }

                Text("Duration", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(30, 45, 60, 90, 120, 180).forEach { mins ->
                        FilterChip(
                            selected = durationMinutes == mins,
                            onClick = { durationMinutes = mins },
                            label = { Text(DateUtils.formatDuration(mins)) },
                        )
                    }
                }

                Text("Block Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BlockType.entries.forEach { type ->
                        FilterChip(
                            selected = blockType == type,
                            onClick = { blockType = type },
                            label = { Text(type.label) },
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Focus Notes / Prep") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        PlannerBlock(
                            id = existing?.id.orEmpty(),
                            date = existing?.date?.ifBlank { selectedDate } ?: selectedDate,
                            startMinutes = startMinutes,
                            durationMinutes = durationMinutes,
                            title = title.trim(),
                            blockType = blockType.name,
                            linkedTaskId = linkedTaskId,
                            notes = notes.trim(),
                            completed = existing?.completed ?: false,
                        ),
                    )
                },
                enabled = title.isNotBlank(),
                modifier = Modifier.testTag("save_block_button"),
            ) {
                Text(if (existing == null) "Schedule" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
