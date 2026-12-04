package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.DateUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.CaptureItem
import com.example.data.model.ChiefOfStaffMessage
import com.example.data.model.GoalItem
import com.example.data.model.PlannerBlock
import com.example.data.model.ProjectItem
import com.example.data.model.TaskItem
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface NorthstarDataSource {
    fun observeProfile(userId: String): Flow<UserProfile?>
    fun observeTasks(userId: String): Flow<List<TaskItem>>
    fun observeProjects(userId: String): Flow<List<ProjectItem>>
    fun observeGoals(userId: String): Flow<List<GoalItem>>
    fun observePlannerBlocks(userId: String): Flow<List<PlannerBlock>>
    fun observeCaptures(userId: String): Flow<List<CaptureItem>>
    fun observeAiMessages(userId: String): Flow<List<ChiefOfStaffMessage>>

    suspend fun saveProfile(
        userId: String,
        displayName: String,
        email: String,
        primaryRole: String,
        northStarStatement: String,
        focusDomains: List<String>,
        dailyFocusHours: Int,
        onboardingCompleted: Boolean,
        isExistingProfile: Boolean,
    ): Result<Unit>

    suspend fun createTask(userId: String, task: TaskItem): Result<String>
    suspend fun updateTask(userId: String, task: TaskItem): Result<Unit>
    suspend fun updateTaskStatus(userId: String, taskId: String, status: String): Result<Unit>
    suspend fun deleteTask(userId: String, taskId: String): Result<Unit>

    suspend fun createProject(userId: String, project: ProjectItem): Result<String>
    suspend fun updateProject(userId: String, project: ProjectItem): Result<Unit>
    suspend fun updateProjectProgress(
        userId: String,
        projectId: String,
        status: String,
        progressPercent: Int,
        nextAction: String,
    ): Result<Unit>
    suspend fun deleteProject(userId: String, projectId: String): Result<Unit>

    suspend fun createGoal(userId: String, goal: GoalItem): Result<String>
    suspend fun updateGoal(userId: String, goal: GoalItem): Result<Unit>
    suspend fun updateGoalProgress(
        userId: String,
        goalId: String,
        currentValue: Int,
        completedMilestones: List<String>,
        habitStreakDays: Int,
        lastCheckInDate: String,
        status: String,
    ): Result<Unit>
    suspend fun deleteGoal(userId: String, goalId: String): Result<Unit>

    suspend fun createPlannerBlock(userId: String, block: PlannerBlock): Result<String>
    suspend fun updatePlannerBlock(userId: String, block: PlannerBlock): Result<Unit>
    suspend fun togglePlannerBlockCompleted(userId: String, blockId: String, completed: Boolean): Result<Unit>
    suspend fun deletePlannerBlock(userId: String, blockId: String): Result<Unit>

    suspend fun createCapture(userId: String, capture: CaptureItem): Result<String>
    suspend fun updateCapture(userId: String, capture: CaptureItem): Result<Unit>
    suspend fun markCaptureProcessed(userId: String, captureId: String, processed: Boolean, linkedTaskId: String): Result<Unit>
    suspend fun deleteCapture(userId: String, captureId: String): Result<Unit>

    suspend fun addAiMessage(
        userId: String,
        role: String,
        content: String,
        contextSnapshot: String = "",
    ): Result<String>
    suspend fun clearAiMessages(userId: String, messageIds: List<String>): Result<Unit>
}

class NorthstarRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : NorthstarDataSource {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private fun requireAuthorizedUserId(expectedUserId: String): String {
        val signedInUid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(signedInUid == expectedUserId) {
            "Signed-in user changed; refusing cross-user Firestore operation."
        }
        return signedInUid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private inline fun <T> observeCollection(
        userId: String,
        collectionName: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId/$collectionName"
        emitAll(
            userDoc(userId).collection(collectionName)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank." }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) {
                        null
                    } else {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                        )
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    override fun observeTasks(userId: String): Flow<List<TaskItem>> =
        observeCollection(userId, "tasks", TaskItem::class.java)

    override fun observeProjects(userId: String): Flow<List<ProjectItem>> =
        observeCollection(userId, "projects", ProjectItem::class.java)

    override fun observeGoals(userId: String): Flow<List<GoalItem>> =
        observeCollection(userId, "goals", GoalItem::class.java)

    override fun observePlannerBlocks(userId: String): Flow<List<PlannerBlock>> =
        observeCollection(userId, "planner_blocks", PlannerBlock::class.java)

    override fun observeCaptures(userId: String): Flow<List<CaptureItem>> =
        observeCollection(userId, "captures", CaptureItem::class.java)

    override fun observeAiMessages(userId: String): Flow<List<ChiefOfStaffMessage>> =
        observeCollection(userId, "ai_messages", ChiefOfStaffMessage::class.java)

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
        val path = "users/$userId"
        val op = if (isExistingProfile) OperationType.UPDATE else OperationType.CREATE
        return try {
            val uid = requireAuthorizedUserId(userId)
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name is required." }
            val cleanDomains = focusDomains.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
            val clampedHours = dailyFocusHours.coerceIn(1, 16)

            val docRef = userDoc(uid)
            if (isExistingProfile) {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "email" to email.trim().take(160),
                    "primaryRole" to primaryRole.trim().take(80),
                    "northStarStatement" to northStarStatement.trim().take(280),
                    "focusDomains" to cleanDomains,
                    "dailyFocusHours" to clampedHours,
                    "onboardingCompleted" to onboardingCompleted,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email.trim().take(160),
                    "primaryRole" to primaryRole.trim().take(80),
                    "northStarStatement" to northStarStatement.trim().take(280),
                    "focusDomains" to cleanDomains,
                    "dailyFocusHours" to clampedHours,
                    "onboardingCompleted" to onboardingCompleted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    override suspend fun createTask(userId: String, task: TaskItem): Result<String> {
        var path = "users/$userId/tasks"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val title = task.title.trim().take(160)
            require(title.isNotEmpty()) { "Task title is required." }
            val docRef = userDoc(uid).collection("tasks").document()
            path = docRef.path

            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", title)
                put("description", task.description.trim().take(1000))
                put("priority", task.priorityEnum.name)
                put("status", task.statusEnum.name)
                put("category", task.category.trim().ifEmpty { "General" }.take(40))
                put("dueDate", task.dueDate.trim().take(20))
                put("recurrence", task.recurrenceEnum.name)
                put("projectId", task.projectId.trim().take(128))
                put("goalId", task.goalId.trim().take(128))
                put("estimatedMinutes", task.estimatedMinutes.coerceIn(0, 1440))
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTask(userId: String, task: TaskItem): Result<Unit> {
        val path = "users/$userId/tasks/${task.id}"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(task.id.isNotBlank()) { "Task ID is required for update." }
            val title = task.title.trim().take(160)
            require(title.isNotEmpty()) { "Task title is required." }

            val updates = mapOf<String, Any>(
                "title" to title,
                "description" to task.description.trim().take(1000),
                "priority" to task.priorityEnum.name,
                "status" to task.statusEnum.name,
                "category" to task.category.trim().ifEmpty { "General" }.take(40),
                "dueDate" to task.dueDate.trim().take(20),
                "recurrence" to task.recurrenceEnum.name,
                "projectId" to task.projectId.trim().take(128),
                "goalId" to task.goalId.trim().take(128),
                "estimatedMinutes" to task.estimatedMinutes.coerceIn(0, 1440),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("tasks").document(task.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateTaskStatus(userId: String, taskId: String, status: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(taskId.isNotBlank()) { "Task ID is required." }
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(taskId.isNotBlank()) { "Task ID is required." }
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createProject(userId: String, project: ProjectItem): Result<String> {
        var path = "users/$userId/projects"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val name = project.name.trim().take(120)
            require(name.isNotEmpty()) { "Project name is required." }
            val docRef = userDoc(uid).collection("projects").document()
            path = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "name" to name,
                "summary" to project.summary.trim().take(1000),
                "domain" to project.domain.trim().ifEmpty { "General" }.take(40),
                "status" to project.statusEnum.name,
                "targetDate" to project.targetDate.trim().take(20),
                "progressPercent" to project.progressPercent.coerceIn(0, 100),
                "nextAction" to project.nextAction.trim().take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProject(userId: String, project: ProjectItem): Result<Unit> {
        val path = "users/$userId/projects/${project.id}"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(project.id.isNotBlank()) { "Project ID is required." }
            val name = project.name.trim().take(120)
            require(name.isNotEmpty()) { "Project name is required." }

            val updates = mapOf<String, Any>(
                "name" to name,
                "summary" to project.summary.trim().take(1000),
                "domain" to project.domain.trim().ifEmpty { "General" }.take(40),
                "status" to project.statusEnum.name,
                "targetDate" to project.targetDate.trim().take(20),
                "progressPercent" to project.progressPercent.coerceIn(0, 100),
                "nextAction" to project.nextAction.trim().take(200),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("projects").document(project.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProjectProgress(
        userId: String,
        projectId: String,
        status: String,
        progressPercent: Int,
        nextAction: String,
    ): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(projectId.isNotBlank()) { "Project ID is required." }
            userDoc(uid).collection("projects").document(projectId).update(
                mapOf(
                    "status" to status,
                    "progressPercent" to progressPercent.coerceIn(0, 100),
                    "nextAction" to nextAction.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        val path = "users/$userId/projects/$projectId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(projectId.isNotBlank()) { "Project ID is required." }
            userDoc(uid).collection("projects").document(projectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createGoal(userId: String, goal: GoalItem): Result<String> {
        var path = "users/$userId/goals"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val title = goal.title.trim().take(140)
            require(title.isNotEmpty()) { "Goal title is required." }
            val docRef = userDoc(uid).collection("goals").document()
            path = docRef.path

            val cleanMilestones = goal.milestones.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
            val cleanCompleted = goal.completedMilestones.filter { it in cleanMilestones }.take(20)
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to title,
                "description" to goal.description.trim().take(800),
                "domain" to goal.domain.trim().ifEmpty { "General" }.take(40),
                "horizon" to goal.horizonEnum.name,
                "status" to goal.statusEnum.name,
                "targetDate" to goal.targetDate.trim().take(20),
                "targetValue" to goal.targetValue.coerceIn(1, 100000),
                "currentValue" to goal.currentValue.coerceIn(0, 100000),
                "unit" to goal.unit.trim().ifEmpty { "%" }.take(30),
                "milestones" to cleanMilestones,
                "completedMilestones" to cleanCompleted,
                "habitStreakDays" to goal.habitStreakDays.coerceIn(0, 10000),
                "lastCheckInDate" to goal.lastCheckInDate.trim().take(20),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateGoal(userId: String, goal: GoalItem): Result<Unit> {
        val path = "users/$userId/goals/${goal.id}"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(goal.id.isNotBlank()) { "Goal ID is required." }
            val title = goal.title.trim().take(140)
            require(title.isNotEmpty()) { "Goal title is required." }

            val cleanMilestones = goal.milestones.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(20)
            val cleanCompleted = goal.completedMilestones.filter { it in cleanMilestones }.take(20)
            val updates = mapOf<String, Any>(
                "title" to title,
                "description" to goal.description.trim().take(800),
                "domain" to goal.domain.trim().ifEmpty { "General" }.take(40),
                "horizon" to goal.horizonEnum.name,
                "status" to goal.statusEnum.name,
                "targetDate" to goal.targetDate.trim().take(20),
                "targetValue" to goal.targetValue.coerceIn(1, 100000),
                "currentValue" to goal.currentValue.coerceIn(0, 100000),
                "unit" to goal.unit.trim().ifEmpty { "%" }.take(30),
                "milestones" to cleanMilestones,
                "completedMilestones" to cleanCompleted,
                "habitStreakDays" to goal.habitStreakDays.coerceIn(0, 10000),
                "lastCheckInDate" to goal.lastCheckInDate.trim().take(20),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("goals").document(goal.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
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
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(goalId.isNotBlank()) { "Goal ID is required." }
            userDoc(uid).collection("goals").document(goalId).update(
                mapOf(
                    "currentValue" to currentValue.coerceIn(0, 100000),
                    "completedMilestones" to completedMilestones.take(20),
                    "habitStreakDays" to habitStreakDays.coerceIn(0, 10000),
                    "lastCheckInDate" to lastCheckInDate.trim().take(20),
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteGoal(userId: String, goalId: String): Result<Unit> {
        val path = "users/$userId/goals/$goalId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(goalId.isNotBlank()) { "Goal ID is required." }
            userDoc(uid).collection("goals").document(goalId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createPlannerBlock(userId: String, block: PlannerBlock): Result<String> {
        var path = "users/$userId/planner_blocks"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val title = block.title.trim().take(140)
            require(title.isNotEmpty()) { "Time block title is required." }
            val date = block.date.trim().ifEmpty { DateUtils.todayIso() }.take(20)
            val docRef = userDoc(uid).collection("planner_blocks").document()
            path = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "date" to date,
                "startMinutes" to block.startMinutes.coerceIn(0, 1439),
                "durationMinutes" to block.durationMinutes.coerceIn(15, 720),
                "title" to title,
                "blockType" to block.blockTypeEnum.name,
                "linkedTaskId" to block.linkedTaskId.trim().take(128),
                "notes" to block.notes.trim().take(500),
                "completed" to block.completed,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updatePlannerBlock(userId: String, block: PlannerBlock): Result<Unit> {
        val path = "users/$userId/planner_blocks/${block.id}"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(block.id.isNotBlank()) { "Block ID is required." }
            val title = block.title.trim().take(140)
            require(title.isNotEmpty()) { "Time block title is required." }

            val updates = mapOf<String, Any>(
                "date" to block.date.trim().ifEmpty { DateUtils.todayIso() }.take(20),
                "startMinutes" to block.startMinutes.coerceIn(0, 1439),
                "durationMinutes" to block.durationMinutes.coerceIn(15, 720),
                "title" to title,
                "blockType" to block.blockTypeEnum.name,
                "linkedTaskId" to block.linkedTaskId.trim().take(128),
                "notes" to block.notes.trim().take(500),
                "completed" to block.completed,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            userDoc(uid).collection("planner_blocks").document(block.id).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun togglePlannerBlockCompleted(
        userId: String,
        blockId: String,
        completed: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/planner_blocks/$blockId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(blockId.isNotBlank()) { "Block ID is required." }
            userDoc(uid).collection("planner_blocks").document(blockId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deletePlannerBlock(userId: String, blockId: String): Result<Unit> {
        val path = "users/$userId/planner_blocks/$blockId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(blockId.isNotBlank()) { "Block ID is required." }
            userDoc(uid).collection("planner_blocks").document(blockId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun createCapture(userId: String, capture: CaptureItem): Result<String> {
        var path = "users/$userId/captures"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val content = capture.content.trim().take(4000)
            require(content.isNotEmpty()) { "Capture content is required." }
            val title = capture.title.trim().ifEmpty { content.lineSequence().first().take(64) }.take(140)
            val docRef = userDoc(uid).collection("captures").document()
            path = docRef.path

            val cleanTags = capture.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)
            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to title,
                "content" to content,
                "captureType" to capture.captureTypeEnum.name,
                "tags" to cleanTags,
                "processed" to capture.processed,
                "linkedTaskId" to capture.linkedTaskId.trim().take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateCapture(userId: String, capture: CaptureItem): Result<Unit> {
        val path = "users/$userId/captures/${capture.id}"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(capture.id.isNotBlank()) { "Capture ID is required." }
            val content = capture.content.trim().take(4000)
            require(content.isNotEmpty()) { "Capture content is required." }
            val title = capture.title.trim().ifEmpty { content.lineSequence().first().take(64) }.take(140)
            val cleanTags = capture.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(10)

            userDoc(uid).collection("captures").document(capture.id).update(
                mapOf(
                    "title" to title,
                    "content" to content,
                    "captureType" to capture.captureTypeEnum.name,
                    "tags" to cleanTags,
                    "processed" to capture.processed,
                    "linkedTaskId" to capture.linkedTaskId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun markCaptureProcessed(
        userId: String,
        captureId: String,
        processed: Boolean,
        linkedTaskId: String,
    ): Result<Unit> {
        val path = "users/$userId/captures/$captureId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(captureId.isNotBlank()) { "Capture ID is required." }
            userDoc(uid).collection("captures").document(captureId).update(
                mapOf(
                    "processed" to processed,
                    "linkedTaskId" to linkedTaskId.trim().take(128),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteCapture(userId: String, captureId: String): Result<Unit> {
        val path = "users/$userId/captures/$captureId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(captureId.isNotBlank()) { "Capture ID is required." }
            userDoc(uid).collection("captures").document(captureId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun addAiMessage(
        userId: String,
        role: String,
        content: String,
        contextSnapshot: String,
    ): Result<String> {
        var path = "users/$userId/ai_messages"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val cleanContent = content.trim().take(12000)
            require(cleanContent.isNotEmpty()) { "Message content is required." }
            val normalizedRole = if (role == "ASSISTANT") "ASSISTANT" else "USER"
            val docRef = userDoc(uid).collection("ai_messages").document()
            path = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "role" to normalizedRole,
                "content" to cleanContent,
                "contextSnapshot" to contextSnapshot.trim().take(400),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearAiMessages(userId: String, messageIds: List<String>): Result<Unit> {
        val path = "users/$userId/ai_messages"
        return try {
            val uid = requireAuthorizedUserId(userId)
            if (messageIds.isEmpty()) return Result.success(Unit)
            val collection = userDoc(uid).collection("ai_messages")
            messageIds.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.filter { it.isNotBlank() }.forEach { id ->
                    batch.delete(collection.document(id))
                }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
