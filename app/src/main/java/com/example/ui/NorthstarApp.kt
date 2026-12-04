package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.FocusRuntimeController
import com.example.core.NorthstarDestination
import com.example.core.performSignOut
import com.example.data.repository.ChiefOfStaffAiService
import com.example.data.repository.FocusRepository
import com.example.data.repository.NorthstarRepository
import com.example.ui.components.LoadingStatePanel
import com.example.ui.components.NorthstarEmblemBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChiefOfStaffScreen
import com.example.ui.screens.DailyPlannerScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.GlobalSearchDialog
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.NotificationCentreDialog
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.QuickCaptureScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TotalFocusScreen
import com.example.ui.state.NorthstarUiState
import com.example.ui.state.NorthstarViewModel
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.NavySurface
import com.example.ui.theme.NavyVoid
import com.example.ui.theme.SkyBright
import com.example.ui.theme.SkyContainer
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun NorthstarApp(initialRoute: String? = null) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedNorthstarRoot(
                currentUserId = user.uid,
                authEmail = user.email.orEmpty(),
                authDisplayName = user.displayName.orEmpty(),
                initialRoute = initialRoute,
                onSignedOut = { currentUser = null },
            )
        }
    }
}

@Composable
private fun AuthenticatedNorthstarRoot(
    currentUserId: String,
    authEmail: String,
    authDisplayName: String,
    initialRoute: String?,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: NorthstarViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                NorthstarViewModel(
                    repository = NorthstarRepository(db),
                    aiService = ChiefOfStaffAiService(),
                    currentUserId = currentUserId,
                    authEmail = authEmail,
                    authDisplayName = authDisplayName,
                    focusRepository = FocusRepository(db),
                )
            }
        },
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        uiState.isInitialLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(NavyVoid),
                contentAlignment = Alignment.Center,
            ) {
                LoadingStatePanel("Initializing Northstar Command Centre...")
            }
        }

        uiState.needsOnboarding -> {
            OnboardingScreen(
                initialDisplayName = authDisplayName,
                initialProfile = uiState.profile,
                isSaving = uiState.isSavingProfile,
                onCompleteOnboarding = { name, role, statement, domains, hours ->
                    viewModel.saveProfile(
                        displayName = name,
                        primaryRole = role,
                        northStarStatement = statement,
                        focusDomains = domains,
                        dailyFocusHours = hours,
                    )
                },
            )
        }

        else -> {
            NorthstarCommandShell(
                uiState = uiState,
                viewModel = viewModel,
                initialRoute = initialRoute,
                onSignOut = {
                    performSignOut(
                        credentialManager = credentialManager,
                        scope = scope,
                        onSignOutComplete = onSignedOut,
                    )
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NorthstarCommandShell(
    uiState: NorthstarUiState,
    viewModel: NorthstarViewModel,
    initialRoute: String? = null,
    onSignOut: () -> Unit,
) {
    val startDestination = remember(initialRoute) {
        NorthstarDestination.entries.firstOrNull { it.route == initialRoute } ?: NorthstarDestination.DASHBOARD
    }
    var activeDestination by remember(startDestination) { mutableStateOf(startDestination) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val timerState by FocusRuntimeController.timerState.collectAsStateWithLifecycle()

    val alerts = remember(uiState.tasks, uiState.goals, uiState.captures) {
        viewModel.deriveNotifications(uiState)
    }

    LaunchedEffect(uiState.statusBanner) {
        val msg = uiState.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    BackHandler(enabled = activeDestination != NorthstarDestination.DASHBOARD) {
        activeDestination = NorthstarDestination.DASHBOARD
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(NavyVoid),
    ) {
        val isExpandedLayout = maxWidth >= 840.dp

        val navigateTo: (NorthstarDestination) -> Unit = { destination ->
            activeDestination = destination
            if (!isExpandedLayout && drawerState.isOpen) {
                scope.launch { drawerState.close() }
            }
        }

        val scaffoldContent: @Composable () -> Unit = {
            Scaffold(
                containerColor = NavyVoid,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = NavyDeep,
                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        navigationIcon = {
                            if (!isExpandedLayout) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = stringResource(R.string.cd_open_menu),
                                    )
                                }
                            }
                        },
                        title = {
                            Column {
                                Text(
                                    text = activeDestination.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "NORTHSTAR",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GoldAccent,
                                )
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { navigateTo(NorthstarDestination.TOTAL_FOCUS) },
                                modifier = Modifier.testTag("top_bar_total_focus_button"),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (timerState.isSessionActive) {
                                            Badge(containerColor = CoralAlert)
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = stringResource(R.string.cd_focus_shield),
                                        tint = if (activeDestination == NorthstarDestination.TOTAL_FOCUS || timerState.isSessionActive) {
                                            SkyBright
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showSearchDialog = true },
                                modifier = Modifier.testTag("global_search_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = stringResource(R.string.cd_global_search),
                                )
                            }
                            IconButton(
                                onClick = { showNotificationsDialog = true },
                                modifier = Modifier.testTag("notifications_button"),
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (alerts.isNotEmpty()) {
                                            Badge(containerColor = CoralAlert) {
                                                Text(
                                                    text = alerts.size.coerceAtMost(99).toString(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            }
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Notifications,
                                        contentDescription = stringResource(R.string.cd_notifications),
                                    )
                                }
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!isExpandedLayout) {
                        NavigationBar(
                            containerColor = NavyDeep,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            NorthstarDestination.bottomBarDestinations.forEach { dest ->
                                val selected = activeDestination == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(dest) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = dest.shortLabel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = SkyBright,
                                        selectedTextColor = SkyBright,
                                        indicatorColor = SkyContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${dest.route}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    when (activeDestination) {
                        NorthstarDestination.DASHBOARD -> DashboardScreen(
                            uiState = uiState,
                            onNavigate = navigateTo,
                            onAskChiefOfStaff = { prompt ->
                                activeDestination = NorthstarDestination.CHIEF_OF_STAFF
                                viewModel.sendChiefOfStaffPrompt(prompt)
                            },
                            onToggleTaskStatus = viewModel::cycleTaskStatus,
                        )

                        NorthstarDestination.TOTAL_FOCUS -> TotalFocusScreen(
                            uiState = uiState,
                            onSaveRule = viewModel::saveFocusRule,
                            onQuickRestrictApp = viewModel::quickRestrictApp,
                            onTogglePinEssential = viewModel::togglePinEssentialApp,
                            onRecordBlockedAttempt = viewModel::recordBlockedAttempt,
                            onDeleteRule = viewModel::deleteFocusRule,
                            onSaveSchedule = viewModel::saveFocusSchedule,
                            onToggleSchedule = viewModel::toggleFocusSchedule,
                            onDeleteSchedule = viewModel::deleteFocusSchedule,
                            onDeleteSession = viewModel::deleteFocusSession,
                            onStatusMessage = viewModel::showTransientMessage,
                        )

                        NorthstarDestination.CHIEF_OF_STAFF -> ChiefOfStaffScreen(
                            uiState = uiState,
                            provenanceSummary = viewModel.provenanceSummary(),
                            onSendPrompt = viewModel::sendChiefOfStaffPrompt,
                            onClearHistory = viewModel::clearAiConversation,
                        )

                        NorthstarDestination.TASKS -> TasksScreen(
                            uiState = uiState,
                            onSaveTask = viewModel::saveTask,
                            onCycleStatus = viewModel::cycleTaskStatus,
                            onDeleteTask = viewModel::deleteTask,
                        )

                        NorthstarDestination.PLANNER -> DailyPlannerScreen(
                            uiState = uiState,
                            onSelectDate = viewModel::selectPlannerDate,
                            onShiftDate = viewModel::shiftPlannerDate,
                            onSaveBlock = viewModel::savePlannerBlock,
                            onToggleBlock = viewModel::togglePlannerBlock,
                            onDeleteBlock = viewModel::deletePlannerBlock,
                        )

                        NorthstarDestination.PROJECTS -> ProjectsScreen(
                            uiState = uiState,
                            onSaveProject = viewModel::saveProject,
                            onUpdateProgress = viewModel::updateProjectProgress,
                            onDeleteProject = viewModel::deleteProject,
                        )

                        NorthstarDestination.GOALS -> GoalsScreen(
                            uiState = uiState,
                            onSaveGoal = viewModel::saveGoal,
                            onIncrementProgress = viewModel::incrementGoalProgress,
                            onToggleMilestone = viewModel::toggleGoalMilestone,
                            onCheckInHabit = viewModel::checkInGoalHabit,
                            onDeleteGoal = viewModel::deleteGoal,
                        )

                        NorthstarDestination.CAPTURE -> QuickCaptureScreen(
                            uiState = uiState,
                            onSaveCapture = viewModel::saveCapture,
                            onPromoteToTask = viewModel::promoteCaptureToTask,
                            onToggleProcessed = viewModel::toggleCaptureProcessed,
                            onDeleteCapture = viewModel::deleteCapture,
                        )

                        NorthstarDestination.SETTINGS -> SettingsScreen(
                            uiState = uiState,
                            authEmail = viewModel.authEmail,
                            exportJsonProvider = viewModel::exportWorkspaceJson,
                            onSaveProfile = { name, role, statement, domains, hours ->
                                viewModel.saveProfile(name, role, statement, domains, hours)
                            },
                            onExportStatus = { msg ->
                                scope.launch { snackbarHostState.showSnackbar(msg) }
                            },
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
        }

        if (isExpandedLayout) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = NavyDeep,
                        modifier = Modifier.width(276.dp),
                    ) {
                        NorthstarSidebarContent(
                            activeDestination = activeDestination,
                            userName = uiState.profile?.displayName.orEmpty(),
                            userRole = uiState.profile?.primaryRole.orEmpty(),
                            onSelect = navigateTo,
                        )
                    }
                },
                content = scaffoldContent,
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = NavyDeep,
                        modifier = Modifier.width(292.dp),
                    ) {
                        NorthstarSidebarContent(
                            activeDestination = activeDestination,
                            userName = uiState.profile?.displayName.orEmpty(),
                            userRole = uiState.profile?.primaryRole.orEmpty(),
                            onSelect = navigateTo,
                        )
                    }
                },
                content = scaffoldContent,
            )
        }
    }

    if (showSearchDialog) {
        GlobalSearchDialog(
            onSearch = { q -> viewModel.searchWorkspace(q, uiState) },
            onSelectDestination = { dest -> activeDestination = dest },
            onDismiss = { showSearchDialog = false },
        )
    }

    if (showNotificationsDialog) {
        NotificationCentreDialog(
            alerts = alerts,
            onSelectDestination = { dest -> activeDestination = dest },
            onDismiss = { showNotificationsDialog = false },
        )
    }
}

@Composable
private fun NorthstarSidebarContent(
    activeDestination: NorthstarDestination,
    userName: String,
    userRole: String,
    onSelect: (NorthstarDestination) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        NorthstarEmblemBadge(modifier = Modifier.padding(horizontal = 8.dp))
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Your Life. Your Ambition. One Direction.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        NorthstarDestination.sidebarSections.forEach { (section, destinations) ->
            Text(
                text = section,
                style = MaterialTheme.typography.labelSmall,
                color = GoldAccent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
            destinations.forEach { dest ->
                val selected = dest == activeDestination
                NavigationDrawerItem(
                    label = {
                        Text(
                            text = dest.label,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    },
                    selected = selected,
                    onClick = { onSelect(dest) },
                    icon = {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    colors = NavigationDrawerItemDefaults.colors(
                        selectedContainerColor = SkyContainer,
                        selectedIconColor = SkyBright,
                        selectedTextColor = SkyBright,
                        unselectedContainerColor = NavyDeep,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.testTag("sidebar_${dest.route}"),
                )
            }
            Spacer(Modifier.height(6.dp))
        }

        Spacer(Modifier.weight(1f))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(NavySurface, MaterialTheme.shapes.small)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = userName.ifBlank { "Northstar Member" },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (userRole.isNotBlank()) {
                    Text(
                        text = userRole,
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
