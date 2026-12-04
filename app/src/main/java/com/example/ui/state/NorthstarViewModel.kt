package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.DataExporter
import com.example.core.DateUtils
import com.example.core.FocusRuntimeController
import com.example.core.NorthstarDestination
import com.example.data.model.AlertSeverity
import com.example.data.model.AppRestrictionRule
import com.example.data.model.CaptureItem
import com.example.data.model.CaptureType
import com.example.data.model.ChiefOfStaffMessage
import com.example.data.model.FocusSchedule
import com.example.data.model.FocusSession
import com.example.data.model.GlobalSearchResult
import com.example.data.model.GoalItem
import com.example.data.model.GoalStatus
import com.example.data.model.InstalledAppInfo
import com.example.data.model.NorthstarAlert
import com.example.data.model.NorthstarWorkspaceSnapshot
import com.example.data.model.PlannerBlock
import com.example.data.model.ProjectItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskRecurrence
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.repository.ChiefOfStaffEngine
import com.example.data.repository.FocusDataSource
import com.example.data.repository.NorthstarDataSource
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataLoadState<out T> {
    data object Loading : DataLoadState<Nothing>
    data class Success<T>(val data: T) : DataLoadState<T>
    data class Error(val message: String) : DataLoadState<Nothing>
}

sealed interface AiStreamState {
    data object Idle : AiStreamState
    data object Thinking : AiStreamState
    data class Streaming(val partialText: String) : AiStreamState
    data class Error(val message: String) : AiStreamState
}

data class NorthstarUiState(
    val profileLoad: DataLoadState<UserProfile?> = DataLoadState.Loading,
    val tasksLoad: DataLoadState<List<TaskItem>> = DataLoadState.Loading,
    val projectsLoad: DataLoadState<List<ProjectItem>> = DataLoadState.Loading,
    val goalsLoad: DataLoadState<List<GoalItem>> = DataLoadState.Loading,
    val blocksLoad: DataLoadState<List<PlannerBlock>> = DataLoadState.Loading,
    val capturesLoad: DataLoadState<List<CaptureItem>> = DataLoadState.Loading,
    val messagesLoad: DataLoadState<List<ChiefOfStaffMessage>> = DataLoadState.Loading,
    val focusSessionsLoad: DataLoadState<List<FocusSession>> = DataLoadState.Success(emptyList()),
    val focusRulesLoad: DataLoadState<List<AppRestrictionRule>> = DataLoadState.Success(emptyList()),
    val focusSchedulesLoad: DataLoadState<List<FocusSchedule>> = DataLoadState.Success(emptyList()),
    val aiStreamState: AiStreamState = AiStreamState.Idle,
    val selectedPlannerDate: String = DateUtils.todayIso(),
    val statusBanner: String? = null,
    val isSavingProfile: Boolean = false,
) {
    val profile: UserProfile? get() = (profileLoad as? DataLoadState.Success)?.data
    val tasks: List<TaskItem> get() = (tasksLoad as? DataLoadState.Success)?.data.orEmpty()
    val projects: List<ProjectItem> get() = (projectsLoad as? DataLoadState.Success)?.data.orEmpty()
    val goals: List<GoalItem> get() = (goalsLoad as? DataLoadState.Success)?.data.orEmpty()
    val plannerBlocks: List<PlannerBlock> get() = (blocksLoad as? DataLoadState.Success)?.data.orEmpty()
    val captures: List<CaptureItem> get() = (capturesLoad as? DataLoadState.Success)?.data.orEmpty()
    val aiMessages: List<ChiefOfStaffMessage> get() = (messagesLoad as? DataLoadState.Success)?.data.orEmpty()
    val focusSessions: List<FocusSession> get() = (focusSessionsLoad as? DataLoadState.Success)?.data.orEmpty()
    val focusRules: List<AppRestrictionRule> get() = (focusRulesLoad as? DataLoadState.Success)?.data.orEmpty()
    val focusSchedules: List<FocusSchedule> get() = (focusSchedulesLoad as? DataLoadState.Success)?.data.orEmpty()

    val isInitialLoading: Boolean
        get() = profileLoad is DataLoadState.Loading

    val needsOnboarding: Boolean
        get() = profileLoad is DataLoadState.Success && (profile == null || !profile!!.onboardingCompleted)

    val workspaceSnapshot: NorthstarWorkspaceSnapshot
        get() = NorthstarWorkspaceSnapshot(
            profile = profile,
            tasks = tasks,
            projects = projects,
            goals = goals,
            plannerBlocks = plannerBlocks,
            captures = captures,
            aiMessages = aiMessages,
            focusSessions = focusSessions,
            focusRules = focusRules,
            focusSchedules = focusSchedules,
        )

    val firstError: String?
        get() = listOf(
            profileLoad,
            tasksLoad,
            projectsLoad,
            goalsLoad,
            blocksLoad,
            capturesLoad,
            messagesLoad,
            focusSessionsLoad,
            focusRulesLoad,
            focusSchedulesLoad,
        )
            .filterIsInstance<DataLoadState.Error>()
            .firstOrNull()
            ?.message
}

class NorthstarViewModel(
    private val repository: NorthstarDataSource,
    private val aiService: ChiefOfStaffEngine,
    val currentUserId: String,
    val authEmail: String = "",
    val authDisplayName: String = "",
    private val focusRepository: FocusDataSource? = null,
) : ViewModel() {

    private val _selectedPlannerDate = MutableStateFlow(DateUtils.todayIso())
    private val _aiStreamState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    private val _statusBanner = MutableStateFlow<String?>(null)
    private val _isSavingProfile = MutableStateFlow(false)

    init {
        FocusRuntimeController.setSessionCompletionListener { completedSession ->
            logFocusSession(completedSession)
        }
    }

    override fun onCleared() {
        FocusRuntimeController.setSessionCompletionListener(null)
        super.onCleared()
    }

    private fun <T> Flow<T>.asLoadState(label: String): Flow<DataLoadState<T>> =
        this.map<T, DataLoadState<T>> { DataLoadState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(DataLoadState.Error(rootError.message ?: "Failed to load $label"))
            }

    private val profileFlow = repository.observeProfile(currentUserId).asLoadState("profile")
    private val tasksFlow = repository.observeTasks(currentUserId)
        .map { list ->
            list.sortedWith(
                compareBy<TaskItem> { it.statusEnum == TaskStatus.DONE }
                    .thenByDescending { it.priorityEnum.weight }
                    .thenBy { it.dueDate.ifBlank { "9999-12-31" } }
                    .thenByDescending { it.createdAt ?: Timestamp(0, 0) },
            )
        }
        .asLoadState("tasks")
    private val projectsFlow = repository.observeProjects(currentUserId)
        .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
        .asLoadState("projects")
    private val goalsFlow = repository.observeGoals(currentUserId)
        .map { list -> list.sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) } }
        .asLoadState("goals")
    private val blocksFlow = repository.observePlannerBlocks(currentUserId)
        .map { list -> list.sortedWith(compareBy<PlannerBlock> { it.date }.thenBy { it.startMinutes }) }
        .asLoadState("planner blocks")
    private val capturesFlow = repository.observeCaptures(currentUserId)
        .map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
        .asLoadState("captures")
    private val messagesFlow = repository.observeAiMessages(currentUserId)
        .map { list -> list.sortedBy { it.createdAt ?: Timestamp(0, 0) } }
        .asLoadState("AI messages")

    private val focusSessionsFlow: Flow<DataLoadState<List<FocusSession>>> =
        focusRepository?.observeFocusSessions(currentUserId)
            ?.map { list -> list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) } }
            ?.asLoadState("focus sessions")
            ?: flowOf(DataLoadState.Success(emptyList()))

    private val focusRulesFlow: Flow<DataLoadState<List<AppRestrictionRule>>> =
        focusRepository?.observeFocusRules(currentUserId)
            ?.map { list -> list.sortedBy { it.appLabel.lowercase() } }
            ?.asLoadState("focus rules")
            ?: flowOf(DataLoadState.Success(emptyList()))

    private val focusSchedulesFlow: Flow<DataLoadState<List<FocusSchedule>>> =
        focusRepository?.observeFocusSchedules(currentUserId)
            ?.map { list -> list.sortedBy { it.startMinutes } }
            ?.asLoadState("focus schedules")
            ?: flowOf(DataLoadState.Success(emptyList()))

    private val coreCollectionsFlow = combine(
        profileFlow,
        tasksFlow,
        projectsFlow,
        goalsFlow,
        blocksFlow,
    ) { profile, tasks, projects, goals, blocks ->
        CoreBundle(profile, tasks, projects, goals, blocks)
    }

    private val auxFlow = combine(
        capturesFlow,
        messagesFlow,
        _aiStreamState,
        _selectedPlannerDate,
        _statusBanner,
    ) { captures, messages, aiState, plannerDate, banner ->
        AuxBundle(captures, messages, aiState, plannerDate, banner)
    }

    private val focusBundleFlow = combine(
        focusSessionsFlow,
        focusRulesFlow,
        focusSchedulesFlow,
    ) { sessions, rules, schedules ->
        FocusBundle(sessions, rules, schedules)
    }

    val uiState: StateFlow<NorthstarUiState> = combine(
        coreCollectionsFlow,
        auxFlow,
        focusBundleFlow,
        _isSavingProfile,
    ) { core, aux, focus, savingProfile ->
        NorthstarUiState(
            profileLoad = core.profile,
            tasksLoad = core.tasks,
            projectsLoad = core.projects,
            goalsLoad = core.goals,
            blocksLoad = core.blocks,
            capturesLoad = aux.captures,
            messagesLoad = aux.messages,
            focusSessionsLoad = focus.sessions,
            focusRulesLoad = focus.rules,
            focusSchedulesLoad = focus.schedules,
            aiStreamState = aux.aiState,
            selectedPlannerDate = aux.plannerDate,
            statusBanner = aux.banner,
            isSavingProfile = savingProfile,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = NorthstarUiState(),
    )

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun selectPlannerDate(isoDate: String) {
        _selectedPlannerDate.value = isoDate
    }

    fun shiftPlannerDate(daysDelta: Int) {
        _selectedPlannerDate.value = DateUtils.shiftIsoDate(_selectedPlannerDate.value, daysDelta)
    }

    fun saveProfile(
        displayName: String,
        primaryRole: String,
        northStarStatement: String,
        focusDomains: List<String>,
        dailyFocusHours: Int,
        onComplete: () -> Unit = {},
    ) {
        val cleanName = displayName.trim()
        if (cleanName.isEmpty()) {
            _statusBanner.value = "Please enter your name to continue."
            return
        }
        viewModelScope.launch {
            _isSavingProfile.value = true
            val existing = uiState.value.profile != null
            val result = repository.saveProfile(
                userId = currentUserId,
                displayName = cleanName,
                email = authEmail,
                primaryRole = primaryRole,
                northStarStatement = northStarStatement,
                focusDomains = focusDomains,
                dailyFocusHours = dailyFocusHours,
                onboardingCompleted = true,
                isExistingProfile = existing,
            )
            _isSavingProfile.value = false
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (existing) "Profile updated." else "Welcome to Northstar."
                    onComplete()
                },
                onFailure = { e ->
                    _statusBanner.value = e.localizedMessage ?: "Failed to save profile."
                },
            )
        }
    }

    // --- TASKS CRUD ---

    fun saveTask(task: TaskItem, onSaved: () -> Unit = {}) {
        if (task.title.trim().isEmpty()) {
            _statusBanner.value = "Task title cannot be empty."
            return
        }
        viewModelScope.launch {
            val result = if (task.id.isBlank()) {
                repository.createTask(currentUserId, task).map { Unit }
            } else {
                repository.updateTask(currentUserId, task)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (task.id.isBlank()) "Task created." else "Task updated."
                    onSaved()
                },
                onFailure = { e ->
                    _statusBanner.value = e.localizedMessage ?: "Could not save task."
                },
            )
        }
    }

    fun cycleTaskStatus(task: TaskItem) {
        val nextStatus = when (task.statusEnum) {
            TaskStatus.TODO -> TaskStatus.IN_PROGRESS
            TaskStatus.IN_PROGRESS -> TaskStatus.DONE
            TaskStatus.BLOCKED -> TaskStatus.IN_PROGRESS
            TaskStatus.DONE -> TaskStatus.TODO
        }
        setTaskStatus(task, nextStatus)
    }

    fun setTaskStatus(task: TaskItem, newStatus: TaskStatus) {
        viewModelScope.launch {
            val result = repository.updateTaskStatus(currentUserId, task.id, newStatus.name)
            result.fold(
                onSuccess = {
                    if (newStatus == TaskStatus.DONE && task.recurrenceEnum != TaskRecurrence.NONE) {
                        val nextDue = DateUtils.nextRecurrenceDate(task.dueDate, task.recurrenceEnum.name)
                        val nextTask = task.copy(
                            id = "",
                            status = TaskStatus.TODO.name,
                            dueDate = nextDue,
                        )
                        repository.createTask(currentUserId, nextTask)
                        _statusBanner.value = "Completed! Next ${task.recurrenceEnum.label.lowercase()} task scheduled for $nextDue."
                    }
                },
                onFailure = { e ->
                    _statusBanner.value = e.localizedMessage ?: "Failed to update task status."
                },
            )
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId).fold(
                onSuccess = { _statusBanner.value = "Task deleted." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete task." },
            )
        }
    }

    // --- PROJECTS CRUD ---

    fun saveProject(project: ProjectItem, onSaved: () -> Unit = {}) {
        if (project.name.trim().isEmpty()) {
            _statusBanner.value = "Project name cannot be empty."
            return
        }
        viewModelScope.launch {
            val result = if (project.id.isBlank()) {
                repository.createProject(currentUserId, project).map { Unit }
            } else {
                repository.updateProject(currentUserId, project)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (project.id.isBlank()) "Project created." else "Project updated."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not save project." },
            )
        }
    }

    fun updateProjectProgress(project: ProjectItem, progressPercent: Int) {
        val clamped = progressPercent.coerceIn(0, 100)
        val status = if (clamped >= 100) "COMPLETED" else if (project.status == "COMPLETED") "ACTIVE" else project.status
        viewModelScope.launch {
            repository.updateProjectProgress(
                userId = currentUserId,
                projectId = project.id,
                status = status,
                progressPercent = clamped,
                nextAction = project.nextAction,
            ).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to update project progress."
            }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(currentUserId, projectId).fold(
                onSuccess = { _statusBanner.value = "Project deleted." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete project." },
            )
        }
    }

    // --- GOALS & HABITS CRUD ---

    fun saveGoal(goal: GoalItem, onSaved: () -> Unit = {}) {
        if (goal.title.trim().isEmpty()) {
            _statusBanner.value = "Goal title cannot be empty."
            return
        }
        viewModelScope.launch {
            val result = if (goal.id.isBlank()) {
                repository.createGoal(currentUserId, goal).map { Unit }
            } else {
                repository.updateGoal(currentUserId, goal)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (goal.id.isBlank()) "Goal created." else "Goal updated."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not save goal." },
            )
        }
    }

    fun incrementGoalProgress(goal: GoalItem, delta: Int) {
        val nextVal = (goal.currentValue + delta).coerceIn(0, goal.targetValue.coerceAtLeast(1))
        val nextStatus = if (nextVal >= goal.targetValue) GoalStatus.ACHIEVED.name else GoalStatus.ACTIVE.name
        viewModelScope.launch {
            repository.updateGoalProgress(
                userId = currentUserId,
                goalId = goal.id,
                currentValue = nextVal,
                completedMilestones = goal.completedMilestones,
                habitStreakDays = goal.habitStreakDays,
                lastCheckInDate = goal.lastCheckInDate,
                status = nextStatus,
            ).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to update goal progress."
            }
        }
    }

    fun toggleGoalMilestone(goal: GoalItem, milestone: String) {
        val updated = if (milestone in goal.completedMilestones) {
            goal.completedMilestones - milestone
        } else {
            goal.completedMilestones + milestone
        }
        viewModelScope.launch {
            repository.updateGoalProgress(
                userId = currentUserId,
                goalId = goal.id,
                currentValue = goal.currentValue,
                completedMilestones = updated,
                habitStreakDays = goal.habitStreakDays,
                lastCheckInDate = goal.lastCheckInDate,
                status = goal.status,
            ).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to toggle milestone."
            }
        }
    }

    fun checkInGoalHabit(goal: GoalItem) {
        val today = DateUtils.todayIso()
        if (goal.lastCheckInDate == today) {
            _statusBanner.value = "Already checked in today."
            return
        }
        val yesterday = DateUtils.shiftIsoDate(today, -1)
        val nextStreak = if (goal.lastCheckInDate == yesterday) goal.habitStreakDays + 1 else 1
        viewModelScope.launch {
            repository.updateGoalProgress(
                userId = currentUserId,
                goalId = goal.id,
                currentValue = goal.currentValue,
                completedMilestones = goal.completedMilestones,
                habitStreakDays = nextStreak,
                lastCheckInDate = today,
                status = goal.status,
            ).fold(
                onSuccess = { _statusBanner.value = "Habit checked in! Streak: ${nextStreak}d" },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Check-in failed." },
            )
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteGoal(currentUserId, goalId).fold(
                onSuccess = { _statusBanner.value = "Goal deleted." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete goal." },
            )
        }
    }

    // --- DAILY PLANNER CRUD ---

    fun savePlannerBlock(block: PlannerBlock, onSaved: () -> Unit = {}) {
        if (block.title.trim().isEmpty()) {
            _statusBanner.value = "Block title cannot be empty."
            return
        }
        viewModelScope.launch {
            val result = if (block.id.isBlank()) {
                repository.createPlannerBlock(currentUserId, block).map { Unit }
            } else {
                repository.updatePlannerBlock(currentUserId, block)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (block.id.isBlank()) "Time block scheduled." else "Time block updated."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not save block." },
            )
        }
    }

    fun togglePlannerBlock(block: PlannerBlock) {
        viewModelScope.launch {
            repository.togglePlannerBlockCompleted(currentUserId, block.id, !block.completed)
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Could not update block." }
        }
    }

    fun deletePlannerBlock(blockId: String) {
        viewModelScope.launch {
            repository.deletePlannerBlock(currentUserId, blockId).fold(
                onSuccess = { _statusBanner.value = "Time block removed." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete block." },
            )
        }
    }

    // --- QUICK CAPTURE CRUD ---

    fun saveCapture(
        title: String,
        content: String,
        captureType: CaptureType,
        tagsRaw: String,
        existingId: String = "",
        onSaved: () -> Unit = {},
    ) {
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) {
            _statusBanner.value = "Enter a note, idea, or transcript to capture."
            return
        }
        val tags = tagsRaw.split(",", " ")
            .map { it.trim().removePrefix("#") }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(10)
        val item = CaptureItem(
            id = existingId,
            title = title.trim().ifEmpty { cleanContent.lineSequence().first().take(64) },
            content = cleanContent,
            captureType = captureType.name,
            tags = tags,
            processed = false,
        )
        viewModelScope.launch {
            val result = if (existingId.isBlank()) {
                repository.createCapture(currentUserId, item).map { Unit }
            } else {
                repository.updateCapture(currentUserId, item)
            }
            result.fold(
                onSuccess = {
                    _statusBanner.value = if (existingId.isBlank()) "Captured to inbox." else "Capture updated."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to save capture." },
            )
        }
    }

    fun promoteCaptureToTask(capture: CaptureItem) {
        viewModelScope.launch {
            val newTask = TaskItem(
                title = capture.title.ifBlank { capture.content.take(80) },
                description = capture.content,
                priority = TaskPriority.MEDIUM.name,
                status = TaskStatus.TODO.name,
                category = capture.tags.firstOrNull()?.replaceFirstChar { it.uppercase() } ?: "General",
                estimatedMinutes = 30,
            )
            repository.createTask(currentUserId, newTask).fold(
                onSuccess = { taskId ->
                    repository.markCaptureProcessed(currentUserId, capture.id, true, taskId)
                    _statusBanner.value = "Promoted to Tasks."
                },
                onFailure = { e ->
                    _statusBanner.value = e.localizedMessage ?: "Could not promote capture."
                },
            )
        }
    }

    fun toggleCaptureProcessed(capture: CaptureItem) {
        viewModelScope.launch {
            repository.markCaptureProcessed(
                userId = currentUserId,
                captureId = capture.id,
                processed = !capture.processed,
                linkedTaskId = capture.linkedTaskId,
            ).onFailure { e ->
                _statusBanner.value = e.localizedMessage ?: "Failed to update capture."
            }
        }
    }

    fun deleteCapture(captureId: String) {
        viewModelScope.launch {
            repository.deleteCapture(currentUserId, captureId).fold(
                onSuccess = { _statusBanner.value = "Capture deleted." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete capture." },
            )
        }
    }

    // --- AI CHIEF OF STAFF ---

    fun sendChiefOfStaffPrompt(prompt: String) {
        val cleanPrompt = prompt.trim()
        if (cleanPrompt.isEmpty()) return
        if (_aiStreamState.value is AiStreamState.Thinking || _aiStreamState.value is AiStreamState.Streaming) {
            return
        }

        val snapshot = uiState.value.workspaceSnapshot
        val history = uiState.value.aiMessages
        val provenance = aiService.buildProvenanceSummary(snapshot)

        viewModelScope.launch {
            _aiStreamState.value = AiStreamState.Thinking
            val userSaveResult = repository.addAiMessage(
                userId = currentUserId,
                role = "USER",
                content = cleanPrompt,
            )
            if (userSaveResult.isFailure) {
                val msg = userSaveResult.exceptionOrNull()?.localizedMessage ?: "Failed to save message."
                _aiStreamState.value = AiStreamState.Error(msg)
                return@launch
            }

            try {
                val fullReply = aiService.sendBriefingPrompt(
                    userPrompt = cleanPrompt,
                    snapshot = snapshot,
                    history = history,
                    onStreamText = { partial ->
                        _aiStreamState.value = AiStreamState.Streaming(partial)
                    },
                )
                if (fullReply.isBlank()) {
                    _aiStreamState.value = AiStreamState.Error("AI Chief of Staff returned an empty response.")
                    return@launch
                }
                repository.addAiMessage(
                    userId = currentUserId,
                    role = "ASSISTANT",
                    content = fullReply,
                    contextSnapshot = provenance,
                ).fold(
                    onSuccess = { _aiStreamState.value = AiStreamState.Idle },
                    onFailure = { e ->
                        _aiStreamState.value = AiStreamState.Error(
                            e.localizedMessage ?: "Response generated but failed to persist.",
                        )
                    },
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI Chief of Staff request timed out", e)
                _aiStreamState.value = AiStreamState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Chief of Staff failed", e)
                _aiStreamState.value = AiStreamState.Error(
                    e.localizedMessage ?: "Unable to reach AI Chief of Staff right now.",
                )
            }
        }
    }

    fun clearAiConversation() {
        val ids = uiState.value.aiMessages.map { it.id }
        if (ids.isEmpty()) return
        viewModelScope.launch {
            repository.clearAiMessages(currentUserId, ids).fold(
                onSuccess = {
                    _aiStreamState.value = AiStreamState.Idle
                    _statusBanner.value = "Conversation cleared."
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not clear history." },
            )
        }
    }

    // --- DERIVED ALERTS, GLOBAL SEARCH & DATA EXPORT ---

    fun deriveNotifications(state: NorthstarUiState, todayIso: String = DateUtils.todayIso()): List<NorthstarAlert> {
        val alerts = mutableListOf<NorthstarAlert>()

        state.tasks.filter { it.statusEnum != TaskStatus.DONE }.forEach { task ->
            val delta = DateUtils.daysBetween(todayIso, task.dueDate)
            if (delta != null && delta < 0) {
                alerts.add(
                    NorthstarAlert(
                        id = "overdue_${task.id}",
                        title = "Overdue: ${task.title}",
                        subtitle = "${DateUtils.relativeDateLabel(task.dueDate, todayIso)} • ${task.priorityEnum.label} priority",
                        severity = AlertSeverity.URGENT,
                        targetRoute = NorthstarDestination.TASKS.route,
                    ),
                )
            } else if (delta != null && delta in 0..2) {
                alerts.add(
                    NorthstarAlert(
                        id = "due_${task.id}",
                        title = "Deadline approaching: ${task.title}",
                        subtitle = "${DateUtils.relativeDateLabel(task.dueDate, todayIso)} • ${task.category}",
                        severity = AlertSeverity.UPCOMING,
                        targetRoute = NorthstarDestination.TASKS.route,
                    ),
                )
            } else if (task.statusEnum == TaskStatus.BLOCKED) {
                alerts.add(
                    NorthstarAlert(
                        id = "blocked_${task.id}",
                        title = "Blocked task: ${task.title}",
                        subtitle = "Review dependencies or ask Chief of Staff to unblock",
                        severity = AlertSeverity.UPCOMING,
                        targetRoute = NorthstarDestination.TASKS.route,
                    ),
                )
            }
        }

        state.goals.filter { it.statusEnum == GoalStatus.ACTIVE }.forEach { goal ->
            val delta = DateUtils.daysBetween(todayIso, goal.targetDate)
            if (delta != null && delta in 0..7 && goal.progressFraction < 1f) {
                alerts.add(
                    NorthstarAlert(
                        id = "goal_${goal.id}",
                        title = "Goal target soon: ${goal.title}",
                        subtitle = "${DateUtils.relativeDateLabel(goal.targetDate, todayIso)} • ${goal.currentValue}/${goal.targetValue} ${goal.unit}",
                        severity = AlertSeverity.INFO,
                        targetRoute = NorthstarDestination.GOALS.route,
                    ),
                )
            }
        }

        val unprocessed = state.captures.count { !it.processed }
        if (unprocessed >= 3) {
            alerts.add(
                NorthstarAlert(
                    id = "captures_inbox",
                    title = "$unprocessed unprocessed captures in inbox",
                    subtitle = "Review and promote actionable ideas into Tasks",
                    severity = AlertSeverity.INFO,
                    targetRoute = NorthstarDestination.CAPTURE.route,
                ),
            )
        }

        return alerts.sortedBy { it.severity.ordinal }
    }

    fun searchWorkspace(query: String, state: NorthstarUiState): List<GlobalSearchResult> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val results = mutableListOf<GlobalSearchResult>()

        state.tasks.filter {
            q in it.title.lowercase() || q in it.description.lowercase() || q in it.category.lowercase()
        }.forEach { t ->
            results.add(
                GlobalSearchResult(
                    id = "task_${t.id}",
                    title = t.title,
                    subtitle = "${t.statusEnum.label} • ${t.priorityEnum.label} • ${t.category}",
                    moduleLabel = "Task",
                    targetRoute = NorthstarDestination.TASKS.route,
                ),
            )
        }

        state.projects.filter {
            q in it.name.lowercase() || q in it.summary.lowercase() || q in it.domain.lowercase() || q in it.nextAction.lowercase()
        }.forEach { p ->
            results.add(
                GlobalSearchResult(
                    id = "proj_${p.id}",
                    title = p.name,
                    subtitle = "${p.progressPercent}% • ${p.domain} • ${p.statusEnum.label}",
                    moduleLabel = "Project",
                    targetRoute = NorthstarDestination.PROJECTS.route,
                ),
            )
        }

        state.goals.filter {
            q in it.title.lowercase() || q in it.description.lowercase() || q in it.domain.lowercase()
        }.forEach { g ->
            results.add(
                GlobalSearchResult(
                    id = "goal_${g.id}",
                    title = g.title,
                    subtitle = "${g.currentValue}/${g.targetValue} ${g.unit} • ${g.horizonEnum.label}",
                    moduleLabel = "Goal",
                    targetRoute = NorthstarDestination.GOALS.route,
                ),
            )
        }

        state.plannerBlocks.filter {
            q in it.title.lowercase() || q in it.notes.lowercase() || q in it.date.lowercase()
        }.forEach { b ->
            results.add(
                GlobalSearchResult(
                    id = "block_${b.id}",
                    title = b.title,
                    subtitle = "${b.date} • ${DateUtils.formatTimeRange(b.startMinutes, b.durationMinutes)}",
                    moduleLabel = "Planner",
                    targetRoute = NorthstarDestination.PLANNER.route,
                ),
            )
        }

        state.captures.filter {
            q in it.title.lowercase() || q in it.content.lowercase() || it.tags.any { tag -> q in tag.lowercase() }
        }.forEach { c ->
            results.add(
                GlobalSearchResult(
                    id = "cap_${c.id}",
                    title = c.title,
                    subtitle = "${c.captureTypeEnum.label} • ${c.content.take(60)}",
                    moduleLabel = "Capture",
                    targetRoute = NorthstarDestination.CAPTURE.route,
                ),
            )
        }

        return results
    }

    // --- TOTAL FOCUS SUITE CRUD ---

    fun logFocusSession(session: FocusSession, onSaved: () -> Unit = {}) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.createFocusSession(currentUserId, session).fold(
                onSuccess = {
                    val mins = session.loggedMinutes
                    _statusBanner.value = if (session.completed) {
                        "Focus sprint logged (${mins}m)."
                    } else {
                        "Partial focus logged (${mins}m)."
                    }
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not log focus session." },
            )
        }
    }

    fun deleteFocusSession(sessionId: String) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.deleteFocusSession(currentUserId, sessionId).fold(
                onSuccess = { _statusBanner.value = "Focus session removed." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete focus session." },
            )
        }
    }

    fun saveFocusRule(rule: AppRestrictionRule, onSaved: () -> Unit = {}) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.saveFocusRule(currentUserId, rule).fold(
                onSuccess = {
                    _statusBanner.value = "Focus shield rule saved for ${rule.appLabel}."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to save app rule." },
            )
        }
    }

    fun quickRestrictApp(app: InstalledAppInfo, existingRule: AppRestrictionRule?) {
        val updated = existingRule?.copy(
            blockDuringFocus = true,
            requireIntentionPause = true,
            hiddenFromHome = true,
            pinnedEssential = false,
        ) ?: AppRestrictionRule(
            packageName = app.packageName,
            appLabel = app.label,
            category = app.suggestedCategory.name,
            dailyLimitMinutes = 20,
            blockDuringFocus = true,
            requireIntentionPause = true,
            pauseSeconds = 15,
            hiddenFromHome = true,
            pinnedEssential = false,
            blockedAttempts = 0,
        )
        saveFocusRule(updated)
    }

    fun togglePinEssentialApp(app: InstalledAppInfo, existingRule: AppRestrictionRule?) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            val nextPinned = !(existingRule?.pinnedEssential ?: false)
            val updated = existingRule?.copy(
                pinnedEssential = nextPinned,
                hiddenFromHome = if (nextPinned) false else existingRule.hiddenFromHome,
                blockDuringFocus = if (nextPinned) false else existingRule.blockDuringFocus,
                requireIntentionPause = if (nextPinned) false else existingRule.requireIntentionPause,
            ) ?: AppRestrictionRule(
                packageName = app.packageName,
                appLabel = app.label,
                category = app.suggestedCategory.name,
                dailyLimitMinutes = 720,
                blockDuringFocus = false,
                requireIntentionPause = false,
                pauseSeconds = 10,
                hiddenFromHome = false,
                pinnedEssential = true,
                blockedAttempts = 0,
            )
            repo.saveFocusRule(currentUserId, updated).fold(
                onSuccess = {
                    _statusBanner.value = if (nextPinned) {
                        "${app.label} pinned to Focus Home essentials."
                    } else {
                        "${app.label} unpinned from Focus Home."
                    }
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not update pinned app." },
            )
        }
    }

    fun recordBlockedAttempt(rule: AppRestrictionRule) {
        val repo = focusRepository ?: return
        if (rule.id.isBlank()) return
        viewModelScope.launch {
            repo.incrementRuleBlockedAttempts(currentUserId, rule.id, rule.blockedAttempts + 1)
        }
    }

    fun deleteFocusRule(ruleId: String) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.deleteFocusRule(currentUserId, ruleId).fold(
                onSuccess = { _statusBanner.value = "App restriction removed." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to remove rule." },
            )
        }
    }

    fun saveFocusSchedule(schedule: FocusSchedule, onSaved: () -> Unit = {}) {
        val repo = focusRepository ?: return
        if (schedule.name.trim().isEmpty()) {
            _statusBanner.value = "Schedule name cannot be empty."
            return
        }
        viewModelScope.launch {
            repo.saveFocusSchedule(currentUserId, schedule).fold(
                onSuccess = {
                    _statusBanner.value = "Focus schedule \"${schedule.name.trim()}\" saved."
                    onSaved()
                },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Could not save schedule." },
            )
        }
    }

    fun toggleFocusSchedule(schedule: FocusSchedule) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.toggleFocusSchedule(currentUserId, schedule.id, !schedule.enabled)
                .onFailure { e -> _statusBanner.value = e.localizedMessage ?: "Could not toggle schedule." }
        }
    }

    fun deleteFocusSchedule(scheduleId: String) {
        val repo = focusRepository ?: return
        viewModelScope.launch {
            repo.deleteFocusSchedule(currentUserId, scheduleId).fold(
                onSuccess = { _statusBanner.value = "Focus schedule deleted." },
                onFailure = { e -> _statusBanner.value = e.localizedMessage ?: "Failed to delete schedule." },
            )
        }
    }

    fun showTransientMessage(message: String) {
        _statusBanner.value = message
    }

    fun exportWorkspaceJson(): String = DataExporter.buildExportJson(uiState.value.workspaceSnapshot)

    fun provenanceSummary(): String = aiService.buildProvenanceSummary(uiState.value.workspaceSnapshot)

    private data class CoreBundle(
        val profile: DataLoadState<UserProfile?>,
        val tasks: DataLoadState<List<TaskItem>>,
        val projects: DataLoadState<List<ProjectItem>>,
        val goals: DataLoadState<List<GoalItem>>,
        val blocks: DataLoadState<List<PlannerBlock>>,
    )

    private data class AuxBundle(
        val captures: DataLoadState<List<CaptureItem>>,
        val messages: DataLoadState<List<ChiefOfStaffMessage>>,
        val aiState: AiStreamState,
        val plannerDate: String,
        val banner: String?,
    )

    private data class FocusBundle(
        val sessions: DataLoadState<List<FocusSession>>,
        val rules: DataLoadState<List<AppRestrictionRule>>,
        val schedules: DataLoadState<List<FocusSchedule>>,
    )

    private companion object {
        const val TAG = "NorthstarVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
