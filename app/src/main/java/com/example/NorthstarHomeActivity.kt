package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DateUtils
import com.example.core.FocusDeviceManager
import com.example.core.FocusRuntimeController
import com.example.core.configureAppCheck
import com.example.data.model.AppLaunchGateDecision
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusSchedule
import com.example.data.model.InstalledAppInfo
import com.example.data.model.TaskItem
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.repository.FocusRepository
import com.example.data.repository.NorthstarRepository
import com.example.ui.components.NorthstarCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.HardBlockedAppDialog
import com.example.ui.screens.IntentionPauseDialog
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.NorthstarTheme
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NorthstarHomeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Ensure Firebase App Check is configured even if Android cold-starts directly into Home Launcher.
        configureAppCheck(this, intent)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            NorthstarTheme {
                MinimalistFocusHomeScreen(
                    onOpenNorthstarOs = { openTotalFocus ->
                        val launchIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra(EXTRA_START_DESTINATION, if (openTotalFocus) "total_focus" else "dashboard")
                        }
                        startActivity(launchIntent)
                    },
                )
            }
        }
    }

    companion object {
        const val EXTRA_START_DESTINATION = "northstar_start_destination"
    }
}

@Composable
private fun MinimalistFocusHomeScreen(
    onOpenNorthstarOs: (openTotalFocus: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val timerState by FocusRuntimeController.timerState.collectAsStateWithLifecycle()
    val temporaryPasses by FocusRuntimeController.temporaryPasses.collectAsStateWithLifecycle()

    var currentUserId by remember { mutableStateOf(Firebase.auth.currentUser?.uid) }
    var profile by remember { mutableStateOf<UserProfile?>(null) }
    var topTasks by remember { mutableStateOf<List<TaskItem>>(emptyList()) }
    var focusRules by remember { mutableStateOf<List<AppRestrictionRule>>(emptyList()) }
    var focusSchedules by remember { mutableStateOf<List<FocusSchedule>>(emptyList()) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }

    var showAppDrawer by remember { mutableStateOf(false) }
    var showHiddenApps by remember { mutableStateOf(false) }
    var drawerSearch by remember { mutableStateOf("") }
    var activeGateDecision by remember { mutableStateOf<AppLaunchGateDecision?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val db = remember(context) {
        FirebaseFirestore.getInstance(context.applicationContext.getString(R.string.firestore_database_id))
    }
    val northstarRepo = remember(db) { NorthstarRepository(db) }
    val focusRepo = remember(db) { FocusRepository(db) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUserId = auth.currentUser?.uid
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    // Live clock updates every 15s
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    // Load installed apps & refresh on resume
    LaunchedEffect(Unit) {
        installedApps = FocusDeviceManager.queryLaunchableApps(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                nowMillis = System.currentTimeMillis()
                installedApps = FocusDeviceManager.queryLaunchableApps(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Observe signed-in user's real Firestore profile, tasks, focus rules, and schedules
    LaunchedEffect(currentUserId) {
        val uid = currentUserId
        if (uid == null) {
            profile = null
            topTasks = emptyList()
            focusRules = emptyList()
            focusSchedules = emptyList()
            return@LaunchedEffect
        }
        launch {
            northstarRepo.observeProfile(uid)
                .catch { emit(null) }
                .collect { profile = it }
        }
        launch {
            northstarRepo.observeTasks(uid)
                .catch { emit(emptyList()) }
                .collect { tasks ->
                    topTasks = tasks
                        .filter { it.statusEnum != TaskStatus.DONE }
                        .sortedWith(
                            compareByDescending<TaskItem> { it.priorityEnum.weight }
                                .thenBy { it.dueDate.ifBlank { "9999-12-31" } },
                        )
                        .take(3)
                }
        }
        launch {
            focusRepo.observeFocusRules(uid)
                .catch { emit(emptyList()) }
                .collect { focusRules = it }
        }
        launch {
            focusRepo.observeFocusSchedules(uid)
                .catch { emit(emptyList()) }
                .collect { focusSchedules = it }
        }
    }

    BackHandler(enabled = showAppDrawer) {
        showAppDrawer = false
        drawerSearch = ""
    }

    val rulesByPackage = remember(focusRules) { focusRules.associateBy { it.packageName } }
    val activeSchedulesNow = remember(focusSchedules, nowMillis) {
        val day = FocusDeviceManager.currentDayCode()
        val minute = FocusDeviceManager.currentMinuteOfDay()
        focusSchedules.filter { it.isActiveAt(day, minute) }
    }

    val pinnedEssentials = remember(focusRules, installedApps) {
        val pinnedPackages = focusRules.filter { it.pinnedEssential }.map { it.packageName }.toSet()
        if (pinnedPackages.isNotEmpty()) {
            installedApps.filter { it.packageName in pinnedPackages }
        } else {
            // Calm non-distracting essentials fallback before user pins favorites
            installedApps.filter { !it.isLikelyDistracting }.take(5)
        }
    }

    fun tryOpenApp(app: InstalledAppInfo) {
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
                val ok = FocusDeviceManager.launchExternalApp(context, app.packageName)
                if (!ok) {
                    scope.launch { snackbarHostState.showSnackbar("Unable to open ${app.label}.") }
                }
            }

            is AppLaunchGateDecision.HardBlocked -> {
                val uid = currentUserId
                if (uid != null && decision.rule.id.isNotBlank()) {
                    scope.launch {
                        focusRepo.incrementRuleBlockedAttempts(uid, decision.rule.id, decision.rule.blockedAttempts + 1)
                    }
                }
                activeGateDecision = decision
            }

            is AppLaunchGateDecision.IntentionPauseRequired -> {
                activeGateDecision = decision
            }
        }
    }

    val clockText = remember(nowMillis) {
        SimpleDateFormat("HH:mm", Locale.US).format(Date(nowMillis))
    }

    Scaffold(
        containerColor = NavyVoid,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(NavyVoid, NavyDeep, NavyVoid),
                    ),
                )
                .padding(innerPadding)
                .safeDrawingPadding(),
        ) {
            if (!showAppDrawer) {
                // MINIMALIST NORTHSTAR FOCUS HOME
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                ) {
                    // 1. Minimalist Clock & Direction Header
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column {
                            Text(
                                text = clockText,
                                style = MaterialTheme.typography.displayLarge.copy(fontSize = 54.sp),
                                color = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.testTag("launcher_clock_text"),
                            )
                            Text(
                                text = DateUtils.fullDateHeader(nowMillis).uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = GoldAccent,
                            )
                        }
                        if (timerState.isSessionActive || activeSchedulesNow.isNotEmpty()) {
                            StatusPill(
                                label = "SHIELD ON",
                                containerColor = CoralContainer,
                                contentColor = CoralAlert,
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    Text(
                        text = profile?.northStarStatement?.ifBlank { "Your Life. Your Ambition. One Direction." }
                            ?: "Your Life. Your Ambition. One Direction.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(Modifier.height(20.dp))

                    // 2. Active Focus Sprint Pill
                    val mins = timerState.remainingSeconds / 60
                    val secs = timerState.remainingSeconds % 60
                    val timerFormatted = String.format(Locale.US, "%02d:%02d", mins, secs)

                    NorthstarCard(
                        containerColor = NavySurface,
                        accentBorder = if (timerState.isSessionActive) SkyBright.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                        onClick = { onOpenNorthstarOs(true) },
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
                                    tint = if (timerState.isSessionActive) SkyBright else GoldAccent,
                                )
                                Column {
                                    Text(
                                        text = if (timerState.isSessionActive) {
                                            "Deep Focus • $timerFormatted"
                                        } else {
                                            "Total Focus Ready ($timerFormatted)"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                    )
                                    Text(
                                        text = if (timerState.isSessionActive) {
                                            "Social apps locked • Tap for full controls"
                                        } else {
                                            "Tap play to lock distractions immediately"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    if (timerState.isRunning) {
                                        FocusRuntimeController.pause()
                                    } else {
                                        FocusRuntimeController.startOrResume(context)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("launcher_focus_toggle_button"),
                            ) {
                                Icon(
                                    imageVector = if (timerState.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (timerState.isRunning) "Pause focus" else "Start focus",
                                    tint = SkyBright,
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))

                    // 3. Today's Top 3 Priorities
                    Text(
                        text = "TODAY'S PRIORITIES",
                        style = MaterialTheme.typography.labelSmall,
                        color = GoldAccent,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (topTasks.isEmpty()) {
                        Text(
                            text = if (currentUserId == null) {
                                "Sign in inside Northstar to display your top tasks here."
                            } else {
                                "All clear — open Northstar to add your next high-leverage action."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            topTasks.forEach { task ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(NavySurface.copy(alpha = 0.7f))
                                        .clickable {
                                            val uid = currentUserId ?: return@clickable
                                            scope.launch {
                                                northstarRepo.updateTaskStatus(uid, task.id, TaskStatus.DONE.name)
                                                snackbarHostState.showSnackbar("Completed: ${task.title}")
                                            }
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Complete ${task.title}",
                                        tint = SkyBright,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.weight(1f))

                    // 4. Calm Text-Only Essentials Dock
                    Text(
                        text = "ESSENTIALS",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        pinnedEssentials.take(5).forEach { app ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { tryOpenApp(app) }
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = app.label,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (app.todayUsageMinutes > 0) {
                                    Text(
                                        text = "${app.todayUsageMinutes}m",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(12.dp))

                    // 5. Bottom Launcher Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = { onOpenNorthstarOs(false) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SkyBright,
                                contentColor = ComposeColor(0xFF041423),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("launcher_open_northstar_button"),
                        ) {
                            Icon(Icons.Rounded.Dashboard, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Northstar OS", fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = { showAppDrawer = true },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("launcher_open_apps_button"),
                        ) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apps")
                        }
                    }
                }
            } else {
                // FOCUS-GATED MINIMALIST APP DRAWER
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "App Drawer",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { showHiddenApps = !showHiddenApps }) {
                                Text(
                                    text = if (showHiddenApps) "Hide Guarded" else "Show Hidden",
                                    color = GoldAccent,
                                )
                            }
                            IconButton(
                                onClick = {
                                    showAppDrawer = false
                                    drawerSearch = ""
                                },
                                modifier = Modifier.testTag("launcher_close_drawer_button"),
                            ) {
                                Icon(Icons.Rounded.Close, contentDescription = "Close app drawer")
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = drawerSearch,
                        onValueChange = { drawerSearch = it },
                        placeholder = { Text("Search apps...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("launcher_drawer_search_input"),
                    )

                    Spacer(Modifier.height(12.dp))

                    val visibleApps = remember(installedApps, rulesByPackage, drawerSearch, showHiddenApps) {
                        val q = drawerSearch.trim()
                        installedApps.filter { app ->
                            val rule = rulesByPackage[app.packageName]
                            val hidden = rule?.hiddenFromHome == true
                            val matchesSearch = q.isEmpty() || app.label.contains(q, ignoreCase = true)
                            matchesSearch && (!hidden || showHiddenApps || q.isNotEmpty())
                        }.sortedBy { it.label.lowercase() }
                    }

                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(visibleApps, key = { it.packageName }) { app ->
                            val rule = rulesByPackage[app.packageName]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { tryOpenApp(app) }
                                    .padding(horizontal = 10.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f),
                                ) {
                                    if (rule?.isRestricted == true) {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Restricted app",
                                            tint = CoralAlert,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = app.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (rule?.isRestricted == true) {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        } else {
                                            MaterialTheme.colorScheme.onBackground
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                if (rule?.isRestricted == true) {
                                    StatusPill(
                                        label = if (rule.dailyLimitMinutes == 0) "Locked" else "${rule.dailyLimitMinutes}m",
                                        containerColor = CoralContainer,
                                        contentColor = CoralAlert,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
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
                    val uid = currentUserId
                    if (uid != null && decision.rule.id.isNotBlank()) {
                        scope.launch {
                            focusRepo.incrementRuleBlockedAttempts(
                                uid,
                                decision.rule.id,
                                decision.rule.blockedAttempts + 1,
                            )
                        }
                    }
                    activeGateDecision = null
                    scope.launch { snackbarHostState.showSnackbar("Distraction resisted! Back to your North Star.") }
                },
                onProceedWithAllowance = { allowanceMinutes, _ ->
                    activeGateDecision = null
                    FocusRuntimeController.grantTemporaryIntentionPass(decision.rule.packageName, allowanceMinutes)
                    val ok = FocusDeviceManager.launchExternalApp(context, decision.rule.packageName)
                    if (!ok) {
                        scope.launch { snackbarHostState.showSnackbar("Unable to open ${decision.rule.appLabel}.") }
                    }
                },
            )
        }

        else -> Unit
    }
}
