package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoNotDisturbOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.NorthstarHomeActivity
import com.example.core.DateUtils
import com.example.core.DeviceFocusCapabilities
import com.example.core.FocusDeviceManager
import com.example.core.FocusRuntimeController
import com.example.data.model.AppLaunchGateDecision
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSchedule
import com.example.data.model.FocusSession
import com.example.data.model.InstalledAppInfo
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricStatCard
import com.example.ui.components.NorthstarCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.state.NorthstarUiState
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldOk
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.GoldContainer
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavyElevated
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import java.util.Locale

private enum class TotalFocusTab(val label: String) {
    TIMER("Focus Timer"),
    SHIELD("App Shield"),
    WALLPAPER("Wallpaper"),
    LAUNCHER("Focus Home"),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TotalFocusScreen(
    uiState: NorthstarUiState,
    onSaveRule: (AppRestrictionRule) -> Unit,
    onQuickRestrictApp: (InstalledAppInfo, AppRestrictionRule?) -> Unit,
    onTogglePinEssential: (InstalledAppInfo, AppRestrictionRule?) -> Unit,
    onRecordBlockedAttempt: (AppRestrictionRule) -> Unit,
    onDeleteRule: (String) -> Unit,
    onSaveSchedule: (FocusSchedule) -> Unit,
    onToggleSchedule: (FocusSchedule) -> Unit,
    onDeleteSchedule: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onStatusMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val timerState by FocusRuntimeController.timerState.collectAsStateWithLifecycle()
    val temporaryPasses by FocusRuntimeController.temporaryPasses.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(TotalFocusTab.TIMER) }
    var capabilities by remember { mutableStateOf(FocusDeviceManager.inspectCapabilities(context)) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var appSearchQuery by remember { mutableStateOf("") }
    var customMinutes by remember { mutableIntStateOf(45) }

    var editingRule by remember { mutableStateOf<AppRestrictionRule?>(null) }
    var editingSchedule by remember { mutableStateOf<FocusSchedule?>(null) }
    var showScheduleDialog by remember { mutableStateOf(false) }
    var showStrictExitDialog by remember { mutableStateOf(false) }
    var activeGateDecision by remember { mutableStateOf<AppLaunchGateDecision?>(null) }

    fun refreshDeviceState() {
        capabilities = FocusDeviceManager.inspectCapabilities(context)
        installedApps = FocusDeviceManager.queryLaunchableApps(context)
    }

    LaunchedEffect(Unit) { refreshDeviceState() }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshDeviceState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val todayIso = DateUtils.todayIso()
    val todayFocusMinutes = remember(uiState.focusSessions, todayIso) {
        uiState.focusSessions.filter { it.date == todayIso }.sumOf { it.loggedMinutes }
    }
    val totalBlockedAttempts = remember(uiState.focusRules) {
        uiState.focusRules.sumOf { it.blockedAttempts }
    }
    val rulesByPackage = remember(uiState.focusRules) {
        uiState.focusRules.associateBy { it.packageName }
    }
    val openTasks = remember(uiState.tasks) {
        uiState.tasks.filter { it.statusEnum != TaskStatus.DONE }
    }
    val activeSchedulesNow = remember(uiState.focusSchedules) {
        val day = FocusDeviceManager.currentDayCode()
        val minute = FocusDeviceManager.currentMinuteOfDay()
        uiState.focusSchedules.filter { it.isActiveAt(day, minute) }
    }

    fun attemptGatedLaunch(app: InstalledAppInfo) {
        val rule = rulesByPackage[app.packageName]
        val decision = FocusDeviceManager.evaluateLaunchGate(
            rule = rule,
            isFocusSessionActive = timerState.isSessionActive,
            activeSchedules = activeSchedulesNow,
            usedMinutesToday = app.todayUsageMinutes,
            bypassedUntilMillis = temporaryPasses[app.packageName],
        )
        when (decision) {
            is AppLaunchGateDecision.Allowed -> {
                val launched = FocusDeviceManager.launchExternalApp(context, app.packageName)
                if (!launched) onStatusMessage("Unable to open ${app.label}.")
            }

            is AppLaunchGateDecision.HardBlocked -> {
                onRecordBlockedAttempt(decision.rule)
                activeGateDecision = decision
            }

            is AppLaunchGateDecision.IntentionPauseRequired -> {
                activeGateDecision = decision
            }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Tab switcher
        ScrollableTabRow(
            selectedTabIndex = selectedTab.ordinal,
            containerColor = NavyDeep,
            contentColor = SkyBright,
            edgePadding = 12.dp,
        ) {
            TotalFocusTab.entries.forEach { tab ->
                Tab(
                    selected = selectedTab == tab,
                    onClick = { selectedTab = tab },
                    text = {
                        Text(
                            text = tab.label,
                            fontWeight = if (selectedTab == tab) FontWeight.SemiBold else FontWeight.Normal,
                        )
                    },
                    modifier = Modifier.testTag("focus_tab_${tab.name.lowercase()}"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("total_focus_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Live Focus Status Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    MetricStatCard(
                        label = "Focused Today",
                        value = DateUtils.formatDuration(todayFocusMinutes),
                        detail = "${uiState.focusSessions.count { it.date == todayIso }} sprints",
                        icon = Icons.Rounded.Timer,
                        accentColor = SkyBright,
                        modifier = Modifier.weight(1f),
                    )
                    MetricStatCard(
                        label = "Shield Blocks",
                        value = "$totalBlockedAttempts",
                        detail = "${uiState.focusRules.count { it.isRestricted }} apps guarded",
                        icon = Icons.Rounded.Shield,
                        accentColor = GoldAccent,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            when (selectedTab) {
                TotalFocusTab.TIMER -> {
                    item {
                        PomodoroCommandCard(
                            timerState = timerState,
                            customMinutes = customMinutes,
                            openTasks = openTasks,
                            hasDndAccess = capabilities.hasDndAccess,
                            onCustomMinutesChange = {
                                customMinutes = it
                                FocusRuntimeController.selectPreset(FocusPreset.CUSTOM, customFocusMinutes = it)
                            },
                            onStartOrResume = { FocusRuntimeController.startOrResume(context) },
                            onPause = { FocusRuntimeController.pause() },
                            onRequestStop = {
                                if (timerState.strictMode && timerState.isSessionActive && timerState.elapsedFocusSeconds >= 10) {
                                    showStrictExitDialog = true
                                } else {
                                    FocusRuntimeController.stopAndReset(context, logPartialIfMeaningful = true)
                                }
                            },
                            onOpenDndSettings = { FocusDeviceManager.openDndPolicySettings(context) },
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Focus Session Log",
                            subtitle = "Synced to Firestore & visible to AI Chief of Staff",
                        )
                    }

                    if (uiState.focusSessions.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Timer,
                                title = "No deep focus sessions yet",
                                description = "Start a Pomodoro sprint above. Restricted social apps will automatically lock while you work.",
                            )
                        }
                    } else {
                        items(uiState.focusSessions.take(15), key = { it.id }) { session ->
                            FocusSessionRow(
                                session = session,
                                onDelete = { onDeleteSession(session.id) },
                            )
                        }
                    }
                }

                TotalFocusTab.SHIELD -> {
                    item {
                        DeviceCapabilitiesCard(
                            capabilities = capabilities,
                            activeSchedulesCount = activeSchedulesNow.size,
                            onOpenHomeSettings = { FocusDeviceManager.openHomeLauncherSettings(context) },
                            onOpenUsageSettings = { FocusDeviceManager.openUsageAccessSettings(context) },
                            onOpenDndSettings = { FocusDeviceManager.openDndPolicySettings(context) },
                            onRefresh = { refreshDeviceState() },
                        )
                    }

                    // Active Focus Schedules
                    item {
                        SectionHeader(
                            title = "Focus Schedules",
                            subtitle = "Automatic lock windows for deep work & night wind-down",
                            actionLabel = "Add Window",
                            actionTag = "add_focus_schedule_button",
                            onAction = {
                                editingSchedule = null
                                showScheduleDialog = true
                            },
                        )
                    }

                    if (uiState.focusSchedules.isEmpty()) {
                        item {
                            NorthstarCard {
                                Text(
                                    text = "No automatic Focus Windows yet",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Create recurring blocks like Morning Deep Work (08:00–11:30) or Night Wind-Down (22:00–07:00) to lock social apps automatically.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = {
                                        editingSchedule = null
                                        showScheduleDialog = true
                                    },
                                    modifier = Modifier.testTag("empty_add_schedule_button"),
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Create Focus Window")
                                }
                            }
                        }
                    } else {
                        items(uiState.focusSchedules, key = { it.id }) { schedule ->
                            FocusScheduleCard(
                                schedule = schedule,
                                isActiveNow = schedule in activeSchedulesNow,
                                onToggle = { onToggleSchedule(schedule) },
                                onEdit = {
                                    editingSchedule = schedule
                                    showScheduleDialog = true
                                },
                                onDelete = { onDeleteSchedule(schedule.id) },
                            )
                        }
                    }

                    // Guarded Apps
                    item {
                        SectionHeader(
                            title = "Restricted Apps (${uiState.focusRules.count { it.isRestricted }})",
                            subtitle = "Tap any rule to edit daily budget, pause delay, or home visibility",
                        )
                    }

                    val restrictedRules = uiState.focusRules.filter { it.isRestricted }
                    if (restrictedRules.isNotEmpty()) {
                        items(restrictedRules, key = { "rule_${it.id}" }) { rule ->
                            val usageMins = installedApps.firstOrNull { it.packageName == rule.packageName }?.todayUsageMinutes ?: 0
                            RestrictedRuleCard(
                                rule = rule,
                                usedMinutesToday = usageMins,
                                hasUsageAccess = capabilities.hasUsageAccess,
                                onEdit = { editingRule = rule },
                                onTestLaunch = {
                                    val appInfo = installedApps.firstOrNull { it.packageName == rule.packageName }
                                        ?: InstalledAppInfo(rule.packageName, rule.appLabel, true, rule.categoryEnum, usageMins)
                                    attemptGatedLaunch(appInfo)
                                },
                            )
                        }
                    }

                    // Installed Apps Picker
                    item {
                        SectionHeader(
                            title = "Device Apps (${installedApps.size})",
                            subtitle = "Detected distracting apps appear first — restrict or pin as essential",
                        )
                    }

                    item {
                        OutlinedTextField(
                            value = appSearchQuery,
                            onValueChange = { appSearchQuery = it },
                            placeholder = { Text("Search installed apps...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shield_app_search_input"),
                        )
                    }

                    val filteredApps = installedApps.filter {
                        appSearchQuery.isBlank() ||
                            it.label.contains(appSearchQuery.trim(), ignoreCase = true) ||
                            it.packageName.contains(appSearchQuery.trim(), ignoreCase = true)
                    }

                    if (filteredApps.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Shield,
                                title = "No matching apps found",
                                description = "Tap Refresh above or adjust your search query.",
                            )
                        }
                    } else {
                        items(filteredApps.take(40), key = { it.packageName }) { app ->
                            val existingRule = rulesByPackage[app.packageName]
                            InstalledAppShieldRow(
                                app = app,
                                rule = existingRule,
                                hasUsageAccess = capabilities.hasUsageAccess,
                                onQuickRestrict = { onQuickRestrictApp(app, existingRule) },
                                onConfigure = {
                                    editingRule = existingRule ?: AppRestrictionRule(
                                        packageName = app.packageName,
                                        appLabel = app.label,
                                        category = app.suggestedCategory.name,
                                        dailyLimitMinutes = 20,
                                        blockDuringFocus = true,
                                        requireIntentionPause = true,
                                        pauseSeconds = 15,
                                        hiddenFromHome = true,
                                        pinnedEssential = false,
                                    )
                                },
                                onTogglePin = { onTogglePinEssential(app, existingRule) },
                            )
                        }
                    }
                }

                TotalFocusTab.WALLPAPER -> {
                    item {
                        FocusWallpaperStudioTab(
                            defaultMantra = uiState.profile?.northStarStatement.orEmpty(),
                            topTaskTitles = openTasks.take(3).map { it.title },
                            onStatusMessage = onStatusMessage,
                        )
                    }
                }

                TotalFocusTab.LAUNCHER -> {
                    item {
                        LauncherControlCard(
                            isDefaultLauncher = capabilities.isDefaultHomeLauncher,
                            pinnedCount = uiState.focusRules.count { it.pinnedEssential },
                            hiddenCount = uiState.focusRules.count { it.hiddenFromHome },
                            onOpenHomeSettings = { FocusDeviceManager.openHomeLauncherSettings(context) },
                            onOpenFocusHomePreview = {
                                context.startActivity(Intent(context, NorthstarHomeActivity::class.java))
                            },
                        )
                    }

                    item {
                        SectionHeader(
                            title = "Pinned Home Essentials",
                            subtitle = "Text-only essentials shown on your Minimalist Northstar Home",
                        )
                    }

                    val pinnedApps = uiState.focusRules.filter { it.pinnedEssential }
                    if (pinnedApps.isEmpty()) {
                        item {
                            NorthstarCard {
                                Text(
                                    text = "No apps pinned yet",
                                    style = MaterialTheme.typography.titleSmall,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Pin calm tools like Phone, Messages, Calendar, or Notes from the App Shield tab so only essential utilities appear on your Focus Home.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(onClick = { selectedTab = TotalFocusTab.SHIELD }) {
                                    Icon(Icons.Rounded.PushPin, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Choose Essentials in App Shield")
                                }
                            }
                        }
                    } else {
                        items(pinnedApps, key = { "pin_${it.id}" }) { rule ->
                            NorthstarCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.appLabel, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            text = "Pinned Essential • Instant Access",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldOk,
                                        )
                                    }
                                    TextButton(
                                        onClick = {
                                            val launched = FocusDeviceManager.launchExternalApp(context, rule.packageName)
                                            if (!launched) onStatusMessage("Unable to open ${rule.appLabel}.")
                                        },
                                    ) {
                                        Text("Open", color = SkyBright)
                                    }
                                    IconButton(onClick = { onDeleteRule(rule.id) }) {
                                        Icon(
                                            Icons.Rounded.DeleteOutline,
                                            contentDescription = "Unpin ${rule.appLabel}",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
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

    // Dialogs
    editingRule?.let { rule ->
        AppRuleEditorDialog(
            initialRule = rule,
            onSave = { updated ->
                onSaveRule(updated)
                editingRule = null
            },
            onDelete = if (rule.id.isNotBlank()) {
                {
                    onDeleteRule(rule.id)
                    editingRule = null
                }
            } else {
                null
            },
            onDismiss = { editingRule = null },
        )
    }

    if (showScheduleDialog) {
        FocusScheduleEditorDialog(
            initialSchedule = editingSchedule,
            onSave = { schedule ->
                onSaveSchedule(schedule)
                showScheduleDialog = false
                editingSchedule = null
            },
            onDismiss = {
                showScheduleDialog = false
                editingSchedule = null
            },
        )
    }

    if (showStrictExitDialog) {
        StrictExitDialog(
            elapsedMinutes = timerState.elapsedFocusSeconds / 60,
            onDismiss = { showStrictExitDialog = false },
            onConfirmExit = { reason, logPartial ->
                showStrictExitDialog = false
                FocusRuntimeController.stopAndReset(
                    context = context,
                    logPartialIfMeaningful = logPartial,
                    exitReason = reason,
                )
            },
        )
    }

    when (val decision = activeGateDecision) {
        is AppLaunchGateDecision.HardBlocked -> {
            HardBlockedAppDialog(
                appLabel = decision.rule.appLabel,
                reason = decision.reason,
                onDismiss = { activeGateDecision = null },
            )
        }

        is AppLaunchGateDecision.IntentionPauseRequired -> {
            IntentionPauseDialog(
                rule = decision.rule,
                usedMinutesToday = decision.usedMinutesToday,
                remainingBudgetMinutes = decision.remainingBudgetMinutes,
                onReturnToFocus = {
                    onRecordBlockedAttempt(decision.rule)
                    activeGateDecision = null
                    onStatusMessage("Distraction resisted! Stay on your North Star.")
                },
                onProceedWithAllowance = { allowanceMinutes, _ ->
                    activeGateDecision = null
                    FocusRuntimeController.grantTemporaryIntentionPass(decision.rule.packageName, allowanceMinutes)
                    val launched = FocusDeviceManager.launchExternalApp(context, decision.rule.packageName)
                    if (!launched) onStatusMessage("Unable to open ${decision.rule.appLabel}.")
                },
            )
        }

        else -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PomodoroCommandCard(
    timerState: com.example.data.model.FocusTimerState,
    customMinutes: Int,
    openTasks: List<TaskItem>,
    hasDndAccess: Boolean,
    onCustomMinutesChange: (Int) -> Unit,
    onStartOrResume: () -> Unit,
    onPause: () -> Unit,
    onRequestStop: () -> Unit,
    onOpenDndSettings: () -> Unit,
) {
    val minutes = timerState.remainingSeconds / 60
    val seconds = timerState.remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", minutes, seconds)

    NorthstarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (timerState.isBreakPhase) "RECOVERY BREAK" else "DEEP FOCUS ENGINE",
                style = MaterialTheme.typography.labelMedium,
                color = if (timerState.isBreakPhase) EmeraldOk else GoldAccent,
            )
            StatusPill(
                label = when {
                    timerState.isRunning && !timerState.isBreakPhase -> "SHIELD LOCKED"
                    timerState.isBreakPhase -> "BREAK"
                    timerState.isPaused -> "PAUSED"
                    else -> "READY"
                },
                containerColor = if (timerState.isSessionActive) CoralContainer else SkyContainer,
                contentColor = if (timerState.isSessionActive) CoralAlert else SkyBright,
            )
        }

        Spacer(Modifier.height(18.dp))

        // Architectural Focus Ring
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp),
            contentAlignment = Alignment.Center,
        ) {
            val ringAccent = if (timerState.isBreakPhase) EmeraldOk else SkyBright
            Canvas(modifier = Modifier.size(196.dp)) {
                val strokeWidth = 10.dp.toPx()
                drawArc(
                    color = Color(0xFF1A2A44),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                drawArc(
                    color = ringAccent,
                    startAngle = -90f,
                    sweepAngle = 360f * timerState.progressFraction,
                    useCenter = false,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = timeText,
                    style = MaterialTheme.typography.displayMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("pomodoro_countdown_text"),
                )
                Text(
                    text = timerState.linkedTaskTitle.ifBlank { timerState.sessionTitle },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        // Presets (disabled while active)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            FocusPreset.entries.forEach { preset ->
                FilterChip(
                    selected = timerState.preset == preset,
                    enabled = !timerState.isRunning && !timerState.isPaused,
                    onClick = {
                        if (preset == FocusPreset.CUSTOM) {
                            FocusRuntimeController.selectPreset(preset, customFocusMinutes = customMinutes)
                        } else {
                            FocusRuntimeController.selectPreset(preset)
                        }
                    },
                    label = { Text(preset.shortLabel) },
                    modifier = Modifier.testTag("preset_${preset.name.lowercase()}"),
                )
            }
        }

        if (timerState.preset == FocusPreset.CUSTOM && !timerState.isRunning && !timerState.isPaused) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = { onCustomMinutesChange((customMinutes - 5).coerceAtLeast(10)) }) {
                    Text("-5m")
                }
                Text("${customMinutes} min sprint", style = MaterialTheme.typography.titleSmall, color = GoldAccent)
                TextButton(onClick = { onCustomMinutesChange((customMinutes + 5).coerceAtMost(180)) }) {
                    Text("+5m")
                }
            }
        }

        // Link to an open Northstar Task
        if (openTasks.isNotEmpty() && !timerState.isRunning && !timerState.isPaused) {
            Spacer(Modifier.height(10.dp))
            Text("Link to Open Task", style = MaterialTheme.typography.labelMedium, color = GoldAccent)
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                FilterChip(
                    selected = timerState.linkedTaskId.isBlank(),
                    onClick = {
                        FocusRuntimeController.configureSession(
                            title = "Deep Focus Sprint",
                            linkedTaskId = "",
                            linkedTaskTitle = "",
                        )
                    },
                    label = { Text("General Focus") },
                )
                openTasks.take(4).forEach { task ->
                    FilterChip(
                        selected = timerState.linkedTaskId == task.id,
                        onClick = {
                            FocusRuntimeController.configureSession(
                                title = task.title,
                                linkedTaskId = task.id,
                                linkedTaskTitle = task.title,
                            )
                        },
                        label = {
                            Text(task.title.take(22), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Strict Mode & Auto-DND toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Strict Lock Mode", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Requires typing a deliberate reason to exit early",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(
                checked = timerState.strictMode,
                onCheckedChange = { FocusRuntimeController.configureSession(strictMode = it) },
                modifier = Modifier.testTag("strict_mode_switch"),
            )
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Auto Do Not Disturb", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = if (hasDndAccess) {
                        "Silences notifications during focus sprints"
                    } else {
                        "Grant Do Not Disturb access to silence notifications"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (hasDndAccess) {
                Switch(
                    checked = timerState.autoDnd,
                    onCheckedChange = { FocusRuntimeController.configureSession(autoDnd = it) },
                    modifier = Modifier.testTag("auto_dnd_switch"),
                )
            } else {
                TextButton(onClick = onOpenDndSettings) {
                    Text("Grant", color = GoldAccent)
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Primary controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = if (timerState.isRunning) onPause else onStartOrResume,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (timerState.isRunning) GoldAccent else SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(50.dp)
                    .testTag("pomodoro_start_pause_button"),
            ) {
                Icon(
                    imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = when {
                        timerState.isRunning -> "Pause"
                        timerState.isPaused -> "Resume Focus"
                        timerState.isBreakPhase -> "Start Break"
                        else -> "Start Total Focus"
                    },
                    fontWeight = FontWeight.SemiBold,
                )
            }

            if (timerState.isRunning || timerState.isPaused || timerState.isBreakPhase) {
                OutlinedButton(
                    onClick = onRequestStop,
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("pomodoro_stop_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Stop,
                        contentDescription = "Stop sprint",
                        tint = CoralAlert,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeviceCapabilitiesCard(
    capabilities: DeviceFocusCapabilities,
    activeSchedulesCount: Int,
    onOpenHomeSettings: () -> Unit,
    onOpenUsageSettings: () -> Unit,
    onOpenDndSettings: () -> Unit,
    onRefresh: () -> Unit,
) {
    NorthstarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Device Focus Controls", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = if (activeSchedulesCount > 0) {
                        "$activeSchedulesCount focus schedule(s) locking social apps right now"
                    } else {
                        "All system integrations are optional & Play-compliant"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (activeSchedulesCount > 0) GoldAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onRefresh, modifier = Modifier.testTag("refresh_focus_capabilities_button")) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh status", tint = SkyBright)
            }
        }
        Spacer(Modifier.height(12.dp))

        CapabilityStatusRow(
            icon = Icons.Rounded.Home,
            title = "Northstar Focus Home Launcher",
            enabled = capabilities.isDefaultHomeLauncher,
            actionLabel = if (capabilities.isDefaultHomeLauncher) "Active" else "Enable",
            onAction = onOpenHomeSettings,
        )
        Spacer(Modifier.height(8.dp))
        CapabilityStatusRow(
            icon = Icons.Rounded.Schedule,
            title = "App Usage Access (Daily Budgets)",
            enabled = capabilities.hasUsageAccess,
            actionLabel = if (capabilities.hasUsageAccess) "Granted" else "Grant",
            onAction = onOpenUsageSettings,
        )
        Spacer(Modifier.height(8.dp))
        CapabilityStatusRow(
            icon = Icons.Rounded.DoNotDisturbOn,
            title = "Do Not Disturb Access",
            enabled = capabilities.hasDndAccess,
            actionLabel = if (capabilities.hasDndAccess) "Granted" else "Grant",
            onAction = onOpenDndSettings,
        )
    }
}

@Composable
private fun CapabilityStatusRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    enabled: Boolean,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(NavyElevated)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (enabled) EmeraldOk else GoldAccent,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onAction) {
            Text(
                text = actionLabel,
                color = if (enabled) EmeraldOk else SkyBright,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun FocusScheduleCard(
    schedule: FocusSchedule,
    isActiveNow: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    NorthstarCard(
        accentBorder = if (isActiveNow) GoldAccent.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
        onClick = onEdit,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(schedule.name, style = MaterialTheme.typography.titleSmall)
                    if (isActiveNow) {
                        StatusPill("ACTIVE", GoldContainer, GoldAccent)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${DateUtils.formatMinutes(schedule.startMinutes)} – ${DateUtils.formatMinutes(schedule.endMinutes)} • ${schedule.daysOfWeek.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Switch(checked = schedule.enabled, onCheckedChange = { onToggle() })
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete schedule",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun RestrictedRuleCard(
    rule: AppRestrictionRule,
    usedMinutesToday: Int,
    hasUsageAccess: Boolean,
    onEdit: () -> Unit,
    onTestLaunch: () -> Unit,
) {
    NorthstarCard(
        accentBorder = CoralAlert.copy(alpha = 0.35f),
        onClick = onEdit,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = CoralAlert, modifier = Modifier.size(16.dp))
                    Text(rule.appLabel, style = MaterialTheme.typography.titleSmall)
                    StatusPill(
                        label = if (rule.dailyLimitMinutes == 0) "0m Lock" else "${rule.dailyLimitMinutes}m/day",
                        containerColor = CoralContainer,
                        contentColor = CoralAlert,
                    )
                }
                Spacer(Modifier.height(4.dp))
                val usageSummary = if (hasUsageAccess) "${usedMinutesToday}m used today • " else ""
                Text(
                    text = "${usageSummary}${rule.pauseSeconds}s pause • ${rule.blockedAttempts} blocked",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onTestLaunch) {
                Text("Open", color = SkyBright)
            }
            IconButton(onClick = onEdit) {
                Icon(Icons.Rounded.Tune, contentDescription = "Configure ${rule.appLabel}", tint = GoldAccent)
            }
        }
    }
}

@Composable
private fun InstalledAppShieldRow(
    app: InstalledAppInfo,
    rule: AppRestrictionRule?,
    hasUsageAccess: Boolean,
    onQuickRestrict: () -> Unit,
    onConfigure: () -> Unit,
    onTogglePin: () -> Unit,
) {
    NorthstarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = app.label,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (rule?.isRestricted == true) {
                        StatusPill("Guarded", CoralContainer, CoralAlert)
                    } else if (rule?.pinnedEssential == true) {
                        StatusPill("Essential", EmeraldContainer, EmeraldOk)
                    } else if (app.isLikelyDistracting) {
                        StatusPill(app.suggestedCategory.label, GoldContainer, GoldAccent)
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = if (hasUsageAccess && app.todayUsageMinutes > 0) {
                        "${app.todayUsageMinutes}m used today"
                    } else {
                        app.packageName
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pin ${app.label} to Focus Home",
                        tint = if (rule?.pinnedEssential == true) EmeraldOk else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (rule?.isRestricted == true) {
                    IconButton(onClick = onConfigure) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Edit rule", tint = SkyBright)
                    }
                } else {
                    TextButton(onClick = onQuickRestrict) {
                        Text("Restrict", color = CoralAlert, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherControlCard(
    isDefaultLauncher: Boolean,
    pinnedCount: Int,
    hiddenCount: Int,
    onOpenHomeSettings: () -> Unit,
    onOpenFocusHomePreview: () -> Unit,
) {
    NorthstarCard(
        accentBorder = if (isDefaultLauncher) EmeraldOk.copy(alpha = 0.5f) else SkyBright.copy(alpha = 0.4f),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Northstar Minimalist Launcher", style = MaterialTheme.typography.titleMedium)
            StatusPill(
                label = if (isDefaultLauncher) "DEFAULT HOME" else "OPTIONAL",
                containerColor = if (isDefaultLauncher) EmeraldContainer else SkyContainer,
                contentColor = if (isDefaultLauncher) EmeraldOk else SkyBright,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Replaces cluttered icon grids with your North Star statement, live Focus Timer, Top 3 Priorities, and a gated distraction-free app drawer ($pinnedCount pinned essentials • $hiddenCount hidden apps).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onOpenFocusHomePreview,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SkyBright,
                    contentColor = Color(0xFF041423),
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("launch_focus_home_preview_button"),
            ) {
                Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Enter Focus Home", fontWeight = FontWeight.SemiBold)
            }
            OutlinedButton(
                onClick = onOpenHomeSettings,
                modifier = Modifier.testTag("set_default_launcher_button"),
            ) {
                Text(if (isDefaultLauncher) "Change Home" else "Set Default")
            }
        }
    }
}

@Composable
private fun FocusSessionRow(
    session: FocusSession,
    onDelete: () -> Unit,
) {
    NorthstarCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = if (session.completed) EmeraldOk else GoldAccent,
                    modifier = Modifier.size(20.dp),
                )
                Column {
                    Text(session.title, style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${session.date} • ${session.loggedMinutes}m • ${session.presetEnum.shortLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete session",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
