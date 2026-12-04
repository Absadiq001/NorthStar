package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.DateUtils
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusDaysOfWeek
import com.example.data.model.FocusSchedule
import com.example.data.model.RestrictedAppCategory
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import kotlinx.coroutines.delay

@Composable
fun HardBlockedAppDialog(
    appLabel: String,
    reason: String,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyElevated,
        icon = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(CoralContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Block,
                    contentDescription = null,
                    tint = CoralAlert,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
        title = {
            Text(
                text = "$appLabel Locked",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = "Stay on your North Star direction. Every distraction blocked compounds your focus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GoldAccent,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier.testTag("hard_blocked_return_focus_button"),
            ) {
                Text("Return to Focus", fontWeight = FontWeight.SemiBold)
            }
        },
    )
}

@Composable
fun IntentionPauseDialog(
    rule: AppRestrictionRule,
    usedMinutesToday: Int,
    remainingBudgetMinutes: Int?,
    onReturnToFocus: () -> Unit,
    onProceedWithAllowance: (allowanceMinutes: Int, intention: String) -> Unit,
) {
    var secondsLeft by remember(rule.packageName) { mutableIntStateOf(rule.pauseSeconds.coerceIn(5, 60)) }
    var intention by remember { mutableStateOf("") }
    var selectedAllowance by remember { mutableIntStateOf(5) }

    LaunchedEffect(rule.packageName) {
        while (secondsLeft > 0) {
            delay(1_000L)
            secondsLeft -= 1
        }
    }

    AlertDialog(
        onDismissRequest = onReturnToFocus,
        containerColor = NavyElevated,
        icon = {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(GoldContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SelfImprovement,
                    contentDescription = null,
                    tint = GoldAccent,
                    modifier = Modifier.size(28.dp),
                )
            }
        },
        title = {
            Text(
                text = "Pause Before Opening ${rule.appLabel}",
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (secondsLeft > 0) {
                    Text(
                        text = "${secondsLeft}s",
                        style = MaterialTheme.typography.displaySmall,
                        color = SkyBright,
                    )
                    Text(
                        text = "Take a slow breath. Do you truly need to open ${rule.appLabel} right now?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Text(
                        text = "Countdown complete. Choose intentionally.",
                        style = MaterialTheme.typography.labelLarge,
                        color = GoldAccent,
                        textAlign = TextAlign.Center,
                    )
                }

                if (remainingBudgetMinutes != null) {
                    Text(
                        text = "Today's usage: ${usedMinutesToday}m • ${remainingBudgetMinutes}m remaining of ${rule.dailyLimitMinutes}m budget",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }

                OutlinedTextField(
                    value = intention,
                    onValueChange = { intention = it.take(120) },
                    label = { Text("Why are you opening this? (optional)") },
                    placeholder = { Text("e.g., Reply to advisor DM") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("intention_reason_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    listOf(5, 10, 15).forEach { mins ->
                        FilterChip(
                            selected = selectedAllowance == mins,
                            onClick = { selectedAllowance = mins },
                            label = { Text("${mins}m pass") },
                            modifier = Modifier.testTag("intention_pass_$mins"),
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onReturnToFocus,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier.testTag("intention_return_focus_button"),
            ) {
                Text("Stay Focused", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onProceedWithAllowance(selectedAllowance, intention.trim()) },
                enabled = secondsLeft == 0,
                modifier = Modifier.testTag("intention_proceed_button"),
            ) {
                Text(
                    text = if (secondsLeft > 0) "Wait ${secondsLeft}s" else "Open (${selectedAllowance}m)",
                    color = if (secondsLeft > 0) MaterialTheme.colorScheme.onSurfaceVariant else GoldAccent,
                )
            }
        },
    )
}

@Composable
fun StrictExitDialog(
    elapsedMinutes: Int,
    onDismiss: () -> Unit,
    onConfirmExit: (reason: String, logPartial: Boolean) -> Unit,
) {
    var reason by remember { mutableStateOf("") }
    var logPartial by remember { mutableStateOf(elapsedMinutes >= 1) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = GoldAccent,
                modifier = Modifier.size(28.dp),
            )
        },
        title = { Text("Strict Focus Mode Active") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "To end this focus sprint early, type a deliberate reason (at least 6 characters).",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it.take(160) },
                    label = { Text("Reason for ending early") },
                    placeholder = { Text("e.g., Urgent call from supervisor") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("strict_exit_reason_input"),
                )
                if (elapsedMinutes >= 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Log ${elapsedMinutes}m completed so far",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Switch(checked = logPartial, onCheckedChange = { logPartial = it })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
            ) {
                Text("Keep Focusing")
            }
        },
        dismissButton = {
            TextButton(
                onClick = { onConfirmExit(reason.trim(), logPartial) },
                enabled = reason.trim().length >= 6,
                modifier = Modifier.testTag("strict_exit_confirm_button"),
            ) {
                Text("End Sprint", color = CoralAlert)
            }
        },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppRuleEditorDialog(
    initialRule: AppRestrictionRule,
    onSave: (AppRestrictionRule) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var category by remember { mutableStateOf(initialRule.categoryEnum) }
    var dailyLimit by remember { mutableIntStateOf(initialRule.dailyLimitMinutes) }
    var blockDuringFocus by remember { mutableStateOf(initialRule.blockDuringFocus) }
    var requirePause by remember { mutableStateOf(initialRule.requireIntentionPause) }
    var pauseSeconds by remember { mutableIntStateOf(initialRule.pauseSeconds.coerceIn(5, 60)) }
    var hiddenFromHome by remember { mutableStateOf(initialRule.hiddenFromHome) }
    var pinnedEssential by remember { mutableStateOf(initialRule.pinnedEssential) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyElevated,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = SkyBright,
            )
        },
        title = { Text("Focus Rule • ${initialRule.appLabel}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Category", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RestrictedAppCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) },
                        )
                    }
                }

                Text(
                    text = if (dailyLimit == 0) "Daily Budget: Total Lock (0m)" else "Daily Budget: ${dailyLimit} min/day",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldAccent,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf(0, 10, 15, 20, 30, 45, 60).forEach { mins ->
                        FilterChip(
                            selected = dailyLimit == mins,
                            onClick = { dailyLimit = mins },
                            label = { Text(if (mins == 0) "0m Lock" else "${mins}m") },
                        )
                    }
                }

                RuleToggleRow(
                    title = "Hard lock during Focus & Schedules",
                    checked = blockDuringFocus,
                    onCheckedChange = {
                        blockDuringFocus = it
                        if (it) pinnedEssential = false
                    },
                )
                RuleToggleRow(
                    title = "Require Intention Pause",
                    checked = requirePause,
                    onCheckedChange = {
                        requirePause = it
                        if (it) pinnedEssential = false
                    },
                )
                if (requirePause) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(5, 10, 15, 30).forEach { sec ->
                            FilterChip(
                                selected = pauseSeconds == sec,
                                onClick = { pauseSeconds = sec },
                                label = { Text("${sec}s") },
                            )
                        }
                    }
                }
                RuleToggleRow(
                    title = "Hide from Focus Home Screen",
                    checked = hiddenFromHome,
                    onCheckedChange = {
                        hiddenFromHome = it
                        if (it) pinnedEssential = false
                    },
                )
                RuleToggleRow(
                    title = "Pin to Focus Home Essentials",
                    checked = pinnedEssential,
                    onCheckedChange = {
                        pinnedEssential = it
                        if (it) {
                            hiddenFromHome = false
                            blockDuringFocus = false
                            requirePause = false
                        }
                    },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        initialRule.copy(
                            category = category.name,
                            dailyLimitMinutes = dailyLimit,
                            blockDuringFocus = blockDuringFocus,
                            requireIntentionPause = requirePause,
                            pauseSeconds = pauseSeconds,
                            hiddenFromHome = hiddenFromHome,
                            pinnedEssential = pinnedEssential,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier.testTag("save_app_rule_button"),
            ) {
                Text("Save Rule", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text("Remove", color = CoralAlert)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel")
                }
            }
        },
    )
}

@Composable
private fun RuleToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusScheduleEditorDialog(
    initialSchedule: FocusSchedule? = null,
    onSave: (FocusSchedule) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initialSchedule?.name ?: "Morning Deep Work") }
    var startMinutes by remember { mutableIntStateOf(initialSchedule?.startMinutes ?: 480) }
    var endMinutes by remember { mutableIntStateOf(initialSchedule?.endMinutes ?: 690) }
    var selectedDays by remember {
        mutableStateOf(initialSchedule?.daysOfWeek?.ifEmpty { FocusDaysOfWeek.weekdays } ?: FocusDaysOfWeek.weekdays)
    }
    var strictMode by remember { mutableStateOf(initialSchedule?.strictMode ?: true) }
    var autoDnd by remember { mutableStateOf(initialSchedule?.autoDnd ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavyElevated,
        title = { Text(if (initialSchedule == null) "New Focus Schedule" else "Edit Focus Schedule") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Quick templates
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            name = "Morning Deep Work"
                            startMinutes = 480
                            endMinutes = 690
                            selectedDays = FocusDaysOfWeek.weekdays
                        },
                    ) { Text("08:00–11:30") }
                    OutlinedButton(
                        onClick = {
                            name = "Afternoon Study"
                            startMinutes = 840
                            endMinutes = 1020
                            selectedDays = FocusDaysOfWeek.weekdays
                        },
                    ) { Text("14:00–17:00") }
                    OutlinedButton(
                        onClick = {
                            name = "Night Wind-Down"
                            startMinutes = 1320
                            endMinutes = 420
                            selectedDays = FocusDaysOfWeek.all
                        },
                    ) { Text("22:00–07:00") }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text("Schedule Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("schedule_name_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Start", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { startMinutes = (startMinutes - 30 + 1440) % 1440 }) { Text("-30m") }
                            Text(DateUtils.formatMinutes(startMinutes), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { startMinutes = (startMinutes + 30) % 1440 }) { Text("+30m") }
                        }
                    }
                    Column {
                        Text("End", style = MaterialTheme.typography.labelSmall, color = GoldAccent)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { endMinutes = (endMinutes - 30 + 1440) % 1440 }) { Text("-30m") }
                            Text(DateUtils.formatMinutes(endMinutes), style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { endMinutes = (endMinutes + 30) % 1440 }) { Text("+30m") }
                        }
                    }
                }

                Text("Active Days", style = MaterialTheme.typography.labelLarge, color = GoldAccent)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FocusDaysOfWeek.all.forEach { day ->
                        val active = day in selectedDays
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedDays = if (active) {
                                    (selectedDays - day).ifEmpty { listOf(day) }
                                } else {
                                    selectedDays + day
                                }
                            },
                            label = { Text(day) },
                        )
                    }
                }

                RuleToggleRow(
                    title = "Strict Lock (block social apps)",
                    checked = strictMode,
                    onCheckedChange = { strictMode = it },
                )
                RuleToggleRow(
                    title = "Auto Do Not Disturb",
                    checked = autoDnd,
                    onCheckedChange = { autoDnd = it },
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        (initialSchedule ?: FocusSchedule()).copy(
                            name = name.trim(),
                            startMinutes = startMinutes,
                            endMinutes = endMinutes,
                            daysOfWeek = selectedDays,
                            strictMode = strictMode,
                            autoDnd = autoDnd,
                            enabled = initialSchedule?.enabled ?: true,
                        ),
                    )
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier.testTag("save_focus_schedule_button"),
            ) {
                Text("Save Schedule", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
