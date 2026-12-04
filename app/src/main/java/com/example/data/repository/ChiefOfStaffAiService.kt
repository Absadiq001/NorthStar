package com.example.data.repository

import android.util.Log
import com.example.core.DateUtils
import com.example.data.model.ChiefOfStaffMessage
import com.example.data.model.NorthstarWorkspaceSnapshot
import com.example.data.model.TaskStatus
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "NorthstarChiefAI"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

interface ChiefOfStaffEngine {
    fun buildProvenanceSummary(snapshot: NorthstarWorkspaceSnapshot): String
    fun buildGroundedContextPrompt(snapshot: NorthstarWorkspaceSnapshot, todayIso: String): String
    suspend fun sendBriefingPrompt(
        userPrompt: String,
        snapshot: NorthstarWorkspaceSnapshot,
        history: List<ChiefOfStaffMessage>,
        onStreamText: (String) -> Unit,
    ): String
}

class ChiefOfStaffAiService : ChiefOfStaffEngine {

    private val chiefSystemInstruction = content {
        text(
            """
            You are NORTHSTAR AI Chief of Staff — a sharp, calm, high-agency executive advisor inside the user's private personal operating system.

            STRICT TRUTHFULNESS & GROUNDING RULES (NON-NEGOTIABLE):
            1. Use ONLY the actual saved records provided in the [NORTHSTAR LIVE CONTEXT] block.
            2. NEVER fabricate, guess, or invent deadlines, task progress, project completion percentages, supervisor meetings, scholarship dates, or financial records.
            3. Always distinguish between:
               - Known Facts (directly observed in the saved records)
               - Assumptions & Data Gaps (what is missing or unrecorded — e.g., if no deadline is set or no financial records exist yet)
               - Recommended Actions (concrete, realistic, prioritized next steps respecting the user's daily focus capacity)
            4. If a section has zero saved records (e.g., no tasks or no planner blocks today), state that explicitly and propose a realistic first action to capture or schedule.

            FORMATTING RULES (STRICT):
            - Write clean, readable plain text — NEVER use markdown syntax such as #, ##, ###, **, __, ---, or code fences.
            - Use short plain section titles on their own line (for example: Known Facts, Assumptions & Data Gaps, Recommended Actions).
            - Use simple bullet points starting with "• " or numbered steps (1., 2., 3.) with concise, executive phrasing.
            """.trimIndent(),
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.4f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = chiefSystemInstruction,
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    override fun buildProvenanceSummary(snapshot: NorthstarWorkspaceSnapshot): String {
        val openTasks = snapshot.tasks.count { it.statusEnum != TaskStatus.DONE }
        val activeProjects = snapshot.projects.count { it.status == "ACTIVE" }
        val activeGoals = snapshot.goals.count { it.status == "ACTIVE" }
        val today = DateUtils.todayIso()
        val todayBlocks = snapshot.plannerBlocks.count { it.date == today }
        val inboxCaptures = snapshot.captures.count { !it.processed }
        val todayFocusMins = snapshot.focusSessions.filter { it.date == today }.sumOf { it.loggedMinutes }
        val restrictedApps = snapshot.focusRules.count { it.isRestricted }
        return "Grounded in $openTasks open tasks, $activeProjects active projects, $activeGoals active goals, $todayBlocks blocks today, $inboxCaptures captures, ${todayFocusMins}m focused today, $restrictedApps restricted apps"
    }

    override fun buildGroundedContextPrompt(
        snapshot: NorthstarWorkspaceSnapshot,
        todayIso: String,
    ): String = buildString {
        appendLine("[NORTHSTAR LIVE CONTEXT]")
        appendLine("Current Date: $todayIso")
        val profile = snapshot.profile
        if (profile != null) {
            appendLine("User Name: ${profile.displayName}")
            if (profile.primaryRole.isNotBlank()) appendLine("Primary Role: ${profile.primaryRole}")
            if (profile.northStarStatement.isNotBlank()) {
                appendLine("North Star Direction: ${profile.northStarStatement}")
            }
            appendLine("Daily Realistic Focus Capacity: ${profile.dailyFocusHours} hours")
            if (profile.focusDomains.isNotEmpty()) {
                appendLine("Focus Domains: ${profile.focusDomains.joinToString(", ")}")
            }
        } else {
            appendLine("Profile: Not yet configured.")
        }

        appendLine()
        appendLine("SAVED TASKS (${snapshot.tasks.size} total):")
        if (snapshot.tasks.isEmpty()) {
            appendLine("- None recorded.")
        } else {
            snapshot.tasks.take(40).forEach { t ->
                val due = t.dueDate.ifBlank { "no deadline set" }
                appendLine(
                    "- [${t.status} | ${t.priority}] ${t.title} (Category: ${t.category}, Due: $due, Est: ${t.estimatedMinutes}m, Recurrence: ${t.recurrence})",
                )
            }
        }

        appendLine()
        appendLine("SAVED PROJECTS (${snapshot.projects.size} total):")
        if (snapshot.projects.isEmpty()) {
            appendLine("- None recorded.")
        } else {
            snapshot.projects.take(20).forEach { p ->
                val target = p.targetDate.ifBlank { "no target date" }
                val next = p.nextAction.ifBlank { "no next action recorded" }
                appendLine(
                    "- [${p.status} | ${p.progressPercent}%] ${p.name} (Domain: ${p.domain}, Target: $target, Next Action: $next)",
                )
            }
        }

        appendLine()
        appendLine("SAVED GOALS & HABITS (${snapshot.goals.size} total):")
        if (snapshot.goals.isEmpty()) {
            appendLine("- None recorded.")
        } else {
            snapshot.goals.take(20).forEach { g ->
                val target = g.targetDate.ifBlank { "no target date" }
                appendLine(
                    "- [${g.status} | ${g.horizon}] ${g.title} (${g.currentValue}/${g.targetValue} ${g.unit}, Domain: ${g.domain}, Target: $target, Milestones: ${g.completedMilestones.size}/${g.milestones.size}, Streak: ${g.habitStreakDays}d)",
                )
            }
        }

        val todayBlocks = snapshot.plannerBlocks
            .filter { it.date == todayIso }
            .sortedBy { it.startMinutes }
        appendLine()
        appendLine("TODAY'S SCHEDULED PLANNER BLOCKS ($todayIso, ${todayBlocks.size} blocks):")
        if (todayBlocks.isEmpty()) {
            appendLine("- No blocks scheduled for today.")
        } else {
            todayBlocks.forEach { b ->
                val range = DateUtils.formatTimeRange(b.startMinutes, b.durationMinutes)
                val state = if (b.completed) "COMPLETED" else "PLANNED"
                appendLine("- $range [$state | ${b.blockType}] ${b.title} (${b.durationMinutes}m)")
            }
        }

        val unprocessedCaptures = snapshot.captures.filter { !it.processed }.take(10)
        appendLine()
        appendLine("UNPROCESSED QUICK CAPTURES (${unprocessedCaptures.size}):")
        if (unprocessedCaptures.isEmpty()) {
            appendLine("- None.")
        } else {
            unprocessedCaptures.forEach { c ->
                appendLine("- [${c.captureType}] ${c.title}: ${c.content.take(180)}")
            }
        }

        val todayFocusSessions = snapshot.focusSessions.filter { it.date == todayIso }
        val todayFocusMinutes = todayFocusSessions.sumOf { it.loggedMinutes }
        val totalBlockedAttempts = snapshot.focusRules.sumOf { it.blockedAttempts }
        appendLine()
        appendLine("TOTAL FOCUS & SOCIAL MEDIA SHIELD:")
        appendLine("- Today's Logged Deep Focus: ${todayFocusMinutes}m across ${todayFocusSessions.size} sessions (${snapshot.focusSessions.size} total saved sessions).")
        if (snapshot.focusRules.isEmpty()) {
            appendLine("- Restricted Apps: None configured yet.")
        } else {
            appendLine("- Restricted Apps (${snapshot.focusRules.size} rules, $totalBlockedAttempts total distraction attempts blocked):")
            snapshot.focusRules.take(15).forEach { r ->
                val budget = if (r.dailyLimitMinutes == 0) "Total Lock" else "${r.dailyLimitMinutes}m/day"
                appendLine("  * ${r.appLabel} (${r.category}, Limit: $budget, FocusLock: ${r.blockDuringFocus}, Pause: ${r.pauseSeconds}s, BlockedAttempts: ${r.blockedAttempts})")
            }
        }
        if (snapshot.focusSchedules.isEmpty()) {
            appendLine("- Recurring Focus Schedules: None configured yet.")
        } else {
            snapshot.focusSchedules.take(10).forEach { s ->
                val state = if (s.enabled) "ON" else "OFF"
                val range = "${DateUtils.formatMinutes(s.startMinutes)}-${DateUtils.formatMinutes(s.endMinutes)}"
                appendLine("  * [$state] ${s.name} ($range, Strict: ${s.strictMode}, AutoDND: ${s.autoDnd})")
            }
        }
        appendLine("[END NORTHSTAR LIVE CONTEXT]")
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    override suspend fun sendBriefingPrompt(
        userPrompt: String,
        snapshot: NorthstarWorkspaceSnapshot,
        history: List<ChiefOfStaffMessage>,
        onStreamText: (String) -> Unit,
    ): String {
        val today = DateUtils.todayIso()
        val groundedContext = buildGroundedContextPrompt(snapshot, today)
        val priorTurns = history.takeLast(8).map { msg ->
            val role = if (msg.role == "ASSISTANT") "model" else "user"
            content(role) { text(msg.content) }
        }

        val fullUserTurn = """
            $groundedContext

            USER REQUEST:
            $userPrompt
        """.trimIndent()

        return runWithFallback { model ->
            val chat = model.startChat(history = priorTurns)
            val accumulated = StringBuilder()
            chat.sendMessageStream(fullUserTurn).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onStreamText(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
    }
}
