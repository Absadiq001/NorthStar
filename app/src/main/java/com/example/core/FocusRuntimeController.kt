package com.example.core

import android.content.Context
import com.example.data.model.FocusPreset
import com.example.data.model.FocusSession
import com.example.data.model.FocusTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Process-wide live Pomodoro / Deep Focus runtime state shared seamlessly between
 * MainActivity (Northstar Command Centre) and NorthstarHomeActivity (Minimalist Home Launcher).
 */
object FocusRuntimeController {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var tickerJob: Job? = null

    private val _timerState = MutableStateFlow(FocusTimerState())
    val timerState: StateFlow<FocusTimerState> = _timerState.asStateFlow()

    // Temporary intentional access grants: packageName -> expiration epoch millis
    private val _temporaryPasses = MutableStateFlow<Map<String, Long>>(emptyMap())
    val temporaryPasses: StateFlow<Map<String, Long>> = _temporaryPasses.asStateFlow()

    private var onSessionCompletedCallback: ((FocusSession) -> Unit)? = null

    fun setSessionCompletionListener(listener: ((FocusSession) -> Unit)?) {
        onSessionCompletedCallback = listener
    }

    fun selectPreset(preset: FocusPreset, customFocusMinutes: Int? = null, customBreakMinutes: Int? = null) {
        if (_timerState.value.isRunning || _timerState.value.isPaused) return
        val focusMins = (customFocusMinutes ?: preset.focusMinutes).coerceIn(5, 180)
        val breakMins = (customBreakMinutes ?: preset.breakMinutes).coerceIn(1, 45)
        _timerState.update {
            it.copy(
                preset = preset,
                focusMinutes = focusMins,
                breakMinutes = breakMins,
                remainingSeconds = focusMins * 60,
                totalSeconds = focusMins * 60,
                isBreakPhase = false,
                elapsedFocusSeconds = 0,
            )
        }
    }

    fun configureSession(
        title: String? = null,
        linkedTaskId: String? = null,
        linkedTaskTitle: String? = null,
        strictMode: Boolean? = null,
        autoDnd: Boolean? = null,
    ) {
        _timerState.update { current ->
            current.copy(
                sessionTitle = title ?: current.sessionTitle,
                linkedTaskId = linkedTaskId ?: current.linkedTaskId,
                linkedTaskTitle = linkedTaskTitle ?: current.linkedTaskTitle,
                strictMode = strictMode ?: current.strictMode,
                autoDnd = autoDnd ?: current.autoDnd,
            )
        }
    }

    fun startOrResume(context: Context? = null) {
        val current = _timerState.value
        if (current.isRunning) return

        val remaining = if (current.remainingSeconds <= 0) {
            (if (current.isBreakPhase) current.breakMinutes else current.focusMinutes) * 60
        } else {
            current.remainingSeconds
        }

        _timerState.update {
            it.copy(
                isRunning = true,
                isPaused = false,
                remainingSeconds = remaining,
                totalSeconds = if (it.totalSeconds <= 0) remaining else it.totalSeconds,
            )
        }

        if (current.autoDnd && !current.isBreakPhase && context != null) {
            FocusDeviceManager.setDoNotDisturbEnabled(context, true)
        }

        startTicker(context?.applicationContext)
    }

    fun pause() {
        tickerJob?.cancel()
        tickerJob = null
        _timerState.update { it.copy(isRunning = false, isPaused = true) }
    }

    fun stopAndReset(context: Context? = null, logPartialIfMeaningful: Boolean = false, exitReason: String = "") {
        val snapshot = _timerState.value
        tickerJob?.cancel()
        tickerJob = null

        if (snapshot.autoDnd && context != null) {
            FocusDeviceManager.setDoNotDisturbEnabled(context, false)
        }

        if (logPartialIfMeaningful && !snapshot.isBreakPhase && snapshot.elapsedFocusSeconds >= 60) {
            val session = FocusSession(
                title = snapshot.sessionTitle.ifBlank { snapshot.linkedTaskTitle.ifBlank { "Deep Focus Sprint" } },
                preset = snapshot.preset.name,
                focusMinutes = snapshot.focusMinutes,
                actualSeconds = snapshot.elapsedFocusSeconds,
                date = DateUtils.todayIso(),
                linkedTaskId = snapshot.linkedTaskId,
                completed = false,
                notes = if (exitReason.isNotBlank()) "Ended early: $exitReason" else "Partial focus session logged",
            )
            onSessionCompletedCallback?.invoke(session)
        }

        val freshSeconds = snapshot.focusMinutes * 60
        _timerState.update {
            it.copy(
                isRunning = false,
                isPaused = false,
                isBreakPhase = false,
                remainingSeconds = freshSeconds,
                totalSeconds = freshSeconds,
                elapsedFocusSeconds = 0,
            )
        }
    }

    fun grantTemporaryIntentionPass(packageName: String, allowanceMinutes: Int) {
        val expiresAt = System.currentTimeMillis() + allowanceMinutes.coerceIn(1, 30) * 60_000L
        _temporaryPasses.update { current -> current + (packageName to expiresAt) }
    }

    fun clearAllTemporaryPasses() {
        _temporaryPasses.value = emptyMap()
    }

    private fun startTicker(appContext: Context?) {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1_000L)
                val cur = _timerState.value
                if (!cur.isRunning) break

                val nextRemaining = (cur.remainingSeconds - 1).coerceAtLeast(0)
                val nextElapsed = if (!cur.isBreakPhase) cur.elapsedFocusSeconds + 1 else cur.elapsedFocusSeconds

                if (nextRemaining > 0) {
                    _timerState.value = cur.copy(
                        remainingSeconds = nextRemaining,
                        elapsedFocusSeconds = nextElapsed,
                    )
                } else {
                    if (!cur.isBreakPhase) {
                        // Focus sprint completed -> log to Firestore and transition to break
                        if (cur.autoDnd && appContext != null) {
                            FocusDeviceManager.setDoNotDisturbEnabled(appContext, false)
                        }
                        val completedSession = FocusSession(
                            title = cur.sessionTitle.ifBlank { cur.linkedTaskTitle.ifBlank { "Deep Focus Sprint" } },
                            preset = cur.preset.name,
                            focusMinutes = cur.focusMinutes,
                            actualSeconds = nextElapsed.coerceAtLeast(cur.focusMinutes * 60),
                            date = DateUtils.todayIso(),
                            linkedTaskId = cur.linkedTaskId,
                            completed = true,
                            notes = if (cur.strictMode) "Strict Total Focus completed" else "Focus session completed",
                        )
                        onSessionCompletedCallback?.invoke(completedSession)

                        val breakSec = cur.breakMinutes * 60
                        _timerState.value = cur.copy(
                            isRunning = false,
                            isPaused = false,
                            isBreakPhase = true,
                            remainingSeconds = breakSec,
                            totalSeconds = breakSec,
                            elapsedFocusSeconds = 0,
                        )
                    } else {
                        // Break finished -> reset ready for next focus sprint
                        val focusSec = cur.focusMinutes * 60
                        _timerState.value = cur.copy(
                            isRunning = false,
                            isPaused = false,
                            isBreakPhase = false,
                            remainingSeconds = focusSec,
                            totalSeconds = focusSec,
                            elapsedFocusSeconds = 0,
                        )
                    }
                    break
                }
            }
        }
    }
}
