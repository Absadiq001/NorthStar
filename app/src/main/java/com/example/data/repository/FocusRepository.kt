package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.DateUtils
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusDaysOfWeek
import com.example.data.model.FocusSchedule
import com.example.data.model.FocusSession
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

interface FocusDataSource {
    fun observeFocusSessions(userId: String): Flow<List<FocusSession>>
    fun observeFocusRules(userId: String): Flow<List<AppRestrictionRule>>
    fun observeFocusSchedules(userId: String): Flow<List<FocusSchedule>>

    suspend fun createFocusSession(userId: String, session: FocusSession): Result<String>
    suspend fun deleteFocusSession(userId: String, sessionId: String): Result<Unit>

    suspend fun saveFocusRule(userId: String, rule: AppRestrictionRule): Result<String>
    suspend fun incrementRuleBlockedAttempts(userId: String, ruleId: String, nextCount: Int): Result<Unit>
    suspend fun deleteFocusRule(userId: String, ruleId: String): Result<Unit>

    suspend fun saveFocusSchedule(userId: String, schedule: FocusSchedule): Result<String>
    suspend fun toggleFocusSchedule(userId: String, scheduleId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteFocusSchedule(userId: String, scheduleId: String): Result<Unit>
}

class FocusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) : FocusDataSource {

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

    override fun observeFocusSessions(userId: String): Flow<List<FocusSession>> =
        observeCollection(userId, "focus_sessions", FocusSession::class.java)

    override fun observeFocusRules(userId: String): Flow<List<AppRestrictionRule>> =
        observeCollection(userId, "focus_rules", AppRestrictionRule::class.java)

    override fun observeFocusSchedules(userId: String): Flow<List<FocusSchedule>> =
        observeCollection(userId, "focus_schedules", FocusSchedule::class.java)

    override suspend fun createFocusSession(userId: String, session: FocusSession): Result<String> {
        var path = "users/$userId/focus_sessions"
        return try {
            val uid = requireAuthorizedUserId(userId)
            val title = session.title.trim().ifEmpty { "Deep Focus Sprint" }.take(140)
            val docRef = userDoc(uid).collection("focus_sessions").document()
            path = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to title,
                "preset" to session.presetEnum.name,
                "focusMinutes" to session.focusMinutes.coerceIn(1, 240),
                "actualSeconds" to session.actualSeconds.coerceIn(0, 14400),
                "date" to session.date.trim().ifEmpty { DateUtils.todayIso() }.take(20),
                "linkedTaskId" to session.linkedTaskId.trim().take(128),
                "linkedBlockId" to session.linkedBlockId.trim().take(128),
                "completed" to session.completed,
                "notes" to session.notes.trim().take(500),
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

    override suspend fun deleteFocusSession(userId: String, sessionId: String): Result<Unit> {
        val path = "users/$userId/focus_sessions/$sessionId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(sessionId.isNotBlank()) { "Session ID is required." }
            userDoc(uid).collection("focus_sessions").document(sessionId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveFocusRule(userId: String, rule: AppRestrictionRule): Result<String> {
        val isNew = rule.id.isBlank()
        var path = if (isNew) "users/$userId/focus_rules" else "users/$userId/focus_rules/${rule.id}"
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            val uid = requireAuthorizedUserId(userId)
            val pkg = rule.packageName.trim().take(160)
            require(pkg.isNotEmpty()) { "App package name is required." }
            val label = rule.appLabel.trim().ifEmpty { pkg }.take(80)

            val collection = userDoc(uid).collection("focus_rules")
            val docRef = if (isNew) collection.document() else collection.document(rule.id)
            path = docRef.path

            if (isNew) {
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "packageName" to pkg,
                    "appLabel" to label,
                    "category" to rule.categoryEnum.name,
                    "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0, 720),
                    "blockDuringFocus" to rule.blockDuringFocus,
                    "requireIntentionPause" to rule.requireIntentionPause,
                    "pauseSeconds" to rule.pauseSeconds.coerceIn(5, 60),
                    "hiddenFromHome" to rule.hiddenFromHome,
                    "pinnedEssential" to rule.pinnedEssential,
                    "blockedAttempts" to rule.blockedAttempts.coerceIn(0, 100000),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "packageName" to pkg,
                    "appLabel" to label,
                    "category" to rule.categoryEnum.name,
                    "dailyLimitMinutes" to rule.dailyLimitMinutes.coerceIn(0, 720),
                    "blockDuringFocus" to rule.blockDuringFocus,
                    "requireIntentionPause" to rule.requireIntentionPause,
                    "pauseSeconds" to rule.pauseSeconds.coerceIn(5, 60),
                    "hiddenFromHome" to rule.hiddenFromHome,
                    "pinnedEssential" to rule.pinnedEssential,
                    "blockedAttempts" to rule.blockedAttempts.coerceIn(0, 100000),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    override suspend fun incrementRuleBlockedAttempts(
        userId: String,
        ruleId: String,
        nextCount: Int,
    ): Result<Unit> {
        val path = "users/$userId/focus_rules/$ruleId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(ruleId.isNotBlank()) { "Rule ID is required." }
            userDoc(uid).collection("focus_rules").document(ruleId).update(
                mapOf(
                    "blockedAttempts" to nextCount.coerceIn(0, 100000),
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

    override suspend fun deleteFocusRule(userId: String, ruleId: String): Result<Unit> {
        val path = "users/$userId/focus_rules/$ruleId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(ruleId.isNotBlank()) { "Rule ID is required." }
            userDoc(uid).collection("focus_rules").document(ruleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveFocusSchedule(userId: String, schedule: FocusSchedule): Result<String> {
        val isNew = schedule.id.isBlank()
        var path = if (isNew) "users/$userId/focus_schedules" else "users/$userId/focus_schedules/${schedule.id}"
        val op = if (isNew) OperationType.CREATE else OperationType.UPDATE
        return try {
            val uid = requireAuthorizedUserId(userId)
            val name = schedule.name.trim().take(100)
            require(name.isNotEmpty()) { "Schedule name is required." }
            val cleanDays = schedule.daysOfWeek
                .map { it.trim().uppercase() }
                .filter { it in FocusDaysOfWeek.all }
                .distinct()
                .take(7)

            val collection = userDoc(uid).collection("focus_schedules")
            val docRef = if (isNew) collection.document() else collection.document(schedule.id)
            path = docRef.path

            if (isNew) {
                val payload = mapOf<String, Any>(
                    "userId" to uid,
                    "name" to name,
                    "startMinutes" to schedule.startMinutes.coerceIn(0, 1439),
                    "endMinutes" to schedule.endMinutes.coerceIn(0, 1439),
                    "daysOfWeek" to cleanDays,
                    "strictMode" to schedule.strictMode,
                    "autoDnd" to schedule.autoDnd,
                    "enabled" to schedule.enabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "name" to name,
                    "startMinutes" to schedule.startMinutes.coerceIn(0, 1439),
                    "endMinutes" to schedule.endMinutes.coerceIn(0, 1439),
                    "daysOfWeek" to cleanDays,
                    "strictMode" to schedule.strictMode,
                    "autoDnd" to schedule.autoDnd,
                    "enabled" to schedule.enabled,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, op, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleFocusSchedule(
        userId: String,
        scheduleId: String,
        enabled: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/focus_schedules/$scheduleId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(scheduleId.isNotBlank()) { "Schedule ID is required." }
            userDoc(uid).collection("focus_schedules").document(scheduleId).update(
                mapOf(
                    "enabled" to enabled,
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

    override suspend fun deleteFocusSchedule(userId: String, scheduleId: String): Result<Unit> {
        val path = "users/$userId/focus_schedules/$scheduleId"
        return try {
            val uid = requireAuthorizedUserId(userId)
            require(scheduleId.isNotBlank()) { "Schedule ID is required." }
            userDoc(uid).collection("focus_schedules").document(scheduleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
