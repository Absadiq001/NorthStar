package com.example

import com.example.core.DateUtils
import com.example.data.model.AlertSeverity
import com.example.data.model.CaptureItem
import com.example.data.model.CaptureType
import com.example.data.model.ChiefOfStaffMessage
import com.example.data.model.GoalItem
import com.example.data.model.NorthstarWorkspaceSnapshot
import com.example.data.model.PlannerBlock
import com.example.data.model.ProjectItem
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.TaskRecurrence
import com.example.data.model.TaskStatus
import com.example.data.model.UserProfile
import com.example.data.repository.ChiefOfStaffAiService
import com.example.data.repository.ChiefOfStaffEngine
import com.example.data.repository.NorthstarDataSource
import com.example.ui.state.NorthstarViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NorthstarCoreTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `date utils calculates recurrence and relative labels accurately`() {
        assertEquals("2026-12-03", DateUtils.nextRecurrenceDate("2026-12-02", "DAILY"))
        assertEquals("2026-12-09", DateUtils.nextRecurrenceDate("2026-12-02", "WEEKLY"))
        assertEquals("2027-01-02", DateUtils.nextRecurrenceDate("2026-12-02", "MONTHLY"))
        assertEquals("Due today", DateUtils.relativeDateLabel("2026-12-02", "2026-12-02"))
        assertEquals("2d overdue", DateUtils.relativeDateLabel("2026-11-30", "2026-12-02"))
        assertEquals("09:00 – 10:30", DateUtils.formatTimeRange(540, 90))
        assertTrue(DateUtils.isValidIsoDate("2026-12-02"))
        assertFalse(DateUtils.isValidIsoDate("not-a-date"))
    }

    @Test
    fun `chief of staff context prompt reports real records and explicitly notes empty sections`() {
        val ai = ChiefOfStaffAiService()
        val snapshot = NorthstarWorkspaceSnapshot(
            profile = UserProfile(displayName = "Abubakar", dailyFocusHours = 5),
            tasks = listOf(
                TaskItem(
                    id = "t1",
                    title = "Analyze experiment logs",
                    priority = TaskPriority.HIGH.name,
                    status = TaskStatus.TODO.name,
                    category = "Research",
                    dueDate = "2026-12-05",
                    estimatedMinutes = 60,
                ),
            ),
        )
        val prompt = ai.buildGroundedContextPrompt(snapshot, "2026-12-02")
        assertTrue(prompt.contains("Analyze experiment logs"))
        assertTrue(prompt.contains("Due: 2026-12-05"))
        assertTrue(prompt.contains("SAVED PROJECTS (0 total):"))
        assertTrue(prompt.contains("- None recorded."))
        assertTrue(prompt.contains("- No blocks scheduled for today."))
    }

    @Test
    fun `viewmodel recurring task completion schedules next occurrence and search finds it`() = runTest {
        val fakeRepo = FakeNorthstarRepository()
        val fakeAi = FakeChiefOfStaffEngine()
        val vm = NorthstarViewModel(
            repository = fakeRepo,
            aiService = fakeAi,
            currentUserId = "uid_1",
            authEmail = "user@example.com",
            authDisplayName = "Abubakar",
        )
        val collectJob = launch { vm.uiState.collect() }
        advanceUntilIdle()

        vm.saveTask(
            TaskItem(
                title = "Weekly Advisor Update",
                priority = TaskPriority.HIGH.name,
                status = TaskStatus.TODO.name,
                category = "Research",
                dueDate = "2026-12-02",
                recurrence = TaskRecurrence.WEEKLY.name,
                estimatedMinutes = 30,
            ),
        )
        advanceUntilIdle()

        assertEquals(1, vm.uiState.value.tasks.size)
        val saved = vm.uiState.value.tasks.first()

        // Complete the recurring task -> should create next week's TODO instance
        vm.setTaskStatus(saved, TaskStatus.DONE)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.tasks.size)
        val nextOccurrence = vm.uiState.value.tasks.first { it.statusEnum == TaskStatus.TODO }
        assertEquals("2026-12-09", nextOccurrence.dueDate)

        // Global search matches the task
        val searchHits = vm.searchWorkspace("advisor", vm.uiState.value)
        assertTrue(searchHits.isNotEmpty())

        // Promote a capture into a task
        vm.saveCapture(
            title = "Scholarship Essay Angle",
            content = "Tie distributed systems thesis to public infrastructure.",
            captureType = CaptureType.IDEA,
            tagsRaw = "scholarship",
        )
        advanceUntilIdle()
        val cap = vm.uiState.value.captures.first()
        vm.promoteCaptureToTask(cap)
        advanceUntilIdle()

        assertTrue(vm.uiState.value.captures.first().processed)
        assertEquals(3, vm.uiState.value.tasks.size)

        // Derived notifications flag overdue tasks
        vm.saveTask(
            TaskItem(
                title = "Overdue Tax Receipt",
                priority = TaskPriority.CRITICAL.name,
                status = TaskStatus.TODO.name,
                category = "Finance",
                dueDate = "2026-11-28",
            ),
        )
        advanceUntilIdle()
        val alerts = vm.deriveNotifications(vm.uiState.value, todayIso = "2026-12-02")
        assertTrue(alerts.any { it.severity == AlertSeverity.URGENT && it.title.contains("Overdue Tax Receipt") })

        collectJob.cancel()
    }
}

private class FakeChiefOfStaffEngine : ChiefOfStaffEngine {
    override fun buildProvenanceSummary(snapshot: NorthstarWorkspaceSnapshot): String =
        "Grounded in ${snapshot.tasks.size} tasks"

    override fun buildGroundedContextPrompt(snapshot: NorthstarWorkspaceSnapshot, todayIso: String): String =
        "context"

    override suspend fun sendBriefingPrompt(
        userPrompt: String,
        snapshot: NorthstarWorkspaceSnapshot,
        history: List<ChiefOfStaffMessage>,
        onStreamText: (String) -> Unit,
    ): String {
        val reply = "Known Facts: ${snapshot.tasks.size} saved tasks."
        onStreamText(reply)
        return reply
    }
}

private class FakeNorthstarRepository : NorthstarDataSource {
    private val profileFlow = MutableStateFlow<UserProfile?>(
        UserProfile(userId = "uid_1", displayName = "Abubakar", onboardingCompleted = true),
    )
    private val tasksFlow = MutableStateFlow<List<TaskItem>>(emptyList())
    private val projectsFlow = MutableStateFlow<List<ProjectItem>>(emptyList())
    private val goalsFlow = MutableStateFlow<List<GoalItem>>(emptyList())
    private val blocksFlow = MutableStateFlow<List<PlannerBlock>>(emptyList())
    private val capturesFlow = MutableStateFlow<List<CaptureItem>>(emptyList())
    private val messagesFlow = MutableStateFlow<List<ChiefOfStaffMessage>>(emptyList())
    private var idSeq = 1

    override fun observeProfile(userId: String): Flow<UserProfile?> = profileFlow
    override fun observeTasks(userId: String): Flow<List<TaskItem>> = tasksFlow
    override fun observeProjects(userId: String): Flow<List<ProjectItem>> = projectsFlow
    override fun observeGoals(userId: String): Flow<List<GoalItem>> = goalsFlow
    override fun observePlannerBlocks(userId: String): Flow<List<PlannerBlock>> = blocksFlow
    override fun observeCaptures(userId: String): Flow<List<CaptureItem>> = capturesFlow
    override fun observeAiMessages(userId: String): Flow<List<ChiefOfStaffMessage>> = messagesFlow

    override suspend fun saveProfile(
        userId: String,
        displayName: String,
        email: String,
        primaryRole: String,
        northStarStatement: String,
        focusDomains: List<String>,
        dailyFocusHours: Int,
        onboardingCompleted: Boolean,
        isExistingProfile: Boolean,
    ): Result<Unit> {
        profileFlow.value = UserProfile(
            id = userId,
            userId = userId,
            displayName = displayName,
            email = email,
            primaryRole = primaryRole,
            northStarStatement = northStarStatement,
            focusDomains = focusDomains,
            dailyFocusHours = dailyFocusHours,
            onboardingCompleted = onboardingCompleted,
        )
        return Result.success(Unit)
    }

    override suspend fun createTask(userId: String, task: TaskItem): Result<String> {
        val newId = "task_${idSeq++}"
        tasksFlow.value = tasksFlow.value + task.copy(id = newId, userId = userId)
        return Result.success(newId)
    }

    override suspend fun updateTask(userId: String, task: TaskItem): Result<Unit> {
        tasksFlow.value = tasksFlow.value.map { if (it.id == task.id) task else it }
        return Result.success(Unit)
    }

    override suspend fun updateTaskStatus(userId: String, taskId: String, status: String): Result<Unit> {
        tasksFlow.value = tasksFlow.value.map { if (it.id == taskId) it.copy(status = status) else it }
        return Result.success(Unit)
    }

    override suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        tasksFlow.value = tasksFlow.value.filterNot { it.id == taskId }
        return Result.success(Unit)
    }

    override suspend fun createProject(userId: String, project: ProjectItem): Result<String> {
        val newId = "proj_${idSeq++}"
        projectsFlow.value = projectsFlow.value + project.copy(id = newId, userId = userId)
        return Result.success(newId)
    }

    override suspend fun updateProject(userId: String, project: ProjectItem): Result<Unit> {
        projectsFlow.value = projectsFlow.value.map { if (it.id == project.id) project else it }
        return Result.success(Unit)
    }

    override suspend fun updateProjectProgress(
        userId: String,
        projectId: String,
        status: String,
        progressPercent: Int,
        nextAction: String,
    ): Result<Unit> {
        projectsFlow.value = projectsFlow.value.map {
            if (it.id == projectId) it.copy(status = status, progressPercent = progressPercent, nextAction = nextAction) else it
        }
        return Result.success(Unit)
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        projectsFlow.value = projectsFlow.value.filterNot { it.id == projectId }
        return Result.success(Unit)
    }

    override suspend fun createGoal(userId: String, goal: GoalItem): Result<String> {
        val newId = "goal_${idSeq++}"
        goalsFlow.value = goalsFlow.value + goal.copy(id = newId, userId = userId)
        return Result.success(newId)
    }

    override suspend fun updateGoal(userId: String, goal: GoalItem): Result<Unit> {
        goalsFlow.value = goalsFlow.value.map { if (it.id == goal.id) goal else it }
        return Result.success(Unit)
    }

    override suspend fun updateGoalProgress(
        userId: String,
        goalId: String,
        currentValue: Int,
        completedMilestones: List<String>,
        habitStreakDays: Int,
        lastCheckInDate: String,
        status: String,
    ): Result<Unit> {
        goalsFlow.value = goalsFlow.value.map {
            if (it.id == goalId) {
                it.copy(
                    currentValue = currentValue,
                    completedMilestones = completedMilestones,
                    habitStreakDays = habitStreakDays,
                    lastCheckInDate = lastCheckInDate,
                    status = status,
                )
            } else {
                it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        goalsFlow.value = goalsFlow.value.filterNot { it.id == goalId }
        return Result.success(Unit)
    }

    override suspend fun createPlannerBlock(userId: String, block: PlannerBlock): Result<String> {
        val newId = "blk_${idSeq++}"
        blocksFlow.value = blocksFlow.value + block.copy(id = newId, userId = userId)
        return Result.success(newId)
    }

    override suspend fun updatePlannerBlock(userId: String, block: PlannerBlock): Result<Unit> {
        blocksFlow.value = blocksFlow.value.map { if (it.id == block.id) block else it }
        return Result.success(Unit)
    }

    override suspend fun togglePlannerBlockCompleted(userId: String, blockId: String, completed: Boolean): Result<Unit> {
        blocksFlow.value = blocksFlow.value.map { if (it.id == blockId) it.copy(completed = completed) else it }
        return Result.success(Unit)
    }

    override suspend fun deletePlannerBlock(userId: String, blockId: String): Result<Unit> {
        blocksFlow.value = blocksFlow.value.filterNot { it.id == blockId }
        return Result.success(Unit)
    }

    override suspend fun createCapture(userId: String, capture: CaptureItem): Result<String> {
        val newId = "cap_${idSeq++}"
        capturesFlow.value = capturesFlow.value + capture.copy(id = newId, userId = userId)
        return Result.success(newId)
    }

    override suspend fun updateCapture(userId: String, capture: CaptureItem): Result<Unit> {
        capturesFlow.value = capturesFlow.value.map { if (it.id == capture.id) capture else it }
        return Result.success(Unit)
    }

    override suspend fun markCaptureProcessed(
        userId: String,
        captureId: String,
        processed: Boolean,
        linkedTaskId: String,
    ): Result<Unit> {
        capturesFlow.value = capturesFlow.value.map {
            if (it.id == captureId) it.copy(processed = processed, linkedTaskId = linkedTaskId) else it
        }
        return Result.success(Unit)
    }

    override suspend fun deleteCapture(userId: String, captureId: String): Result<Unit> {
        capturesFlow.value = capturesFlow.value.filterNot { it.id == captureId }
        return Result.success(Unit)
    }

    override suspend fun addAiMessage(
        userId: String,
        role: String,
        content: String,
        contextSnapshot: String,
    ): Result<String> {
        val newId = "msg_${idSeq++}"
        messagesFlow.value = messagesFlow.value + ChiefOfStaffMessage(
            id = newId,
            userId = userId,
            role = role,
            content = content,
            contextSnapshot = contextSnapshot,
        )
        return Result.success(newId)
    }

    override suspend fun clearAiMessages(userId: String, messageIds: List<String>): Result<Unit> {
        messagesFlow.value = emptyList()
        return Result.success(Unit)
    }
}
