package com.example

import com.example.core.FocusDeviceManager
import com.example.data.model.AppLaunchGateDecision
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusSchedule
import com.example.data.model.FocusSession
import com.example.data.model.NorthstarWorkspaceSnapshot
import com.example.data.model.RestrictedAppCategory
import com.example.data.repository.ChiefOfStaffAiService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TotalFocusSuiteTest {

    @Test
    fun `detects social and video packages accurately`() {
        val (igDistracting, igCategory) = FocusDeviceManager.detectCategory("com.instagram.android")
        assertTrue(igDistracting)
        assertEquals(RestrictedAppCategory.SOCIAL, igCategory)

        val (ytDistracting, ytCategory) = FocusDeviceManager.detectCategory("com.google.android.youtube")
        assertTrue(ytDistracting)
        assertEquals(RestrictedAppCategory.VIDEO, ytCategory)

        val (calcDistracting, calcCategory) = FocusDeviceManager.detectCategory("com.android.calculator2")
        assertFalse(calcDistracting)
        assertEquals(RestrictedAppCategory.OTHER, calcCategory)
    }

    @Test
    fun `focus schedule handles daytime and overnight windows accurately`() {
        val morning = FocusSchedule(
            name = "Morning Deep Work",
            startMinutes = 8 * 60,
            endMinutes = 11 * 60 + 30,
            daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI"),
            enabled = true,
        )
        assertTrue(morning.isActiveAt("MON", 9 * 60))
        assertFalse(morning.isActiveAt("MON", 12 * 60))
        assertFalse(morning.isActiveAt("SUN", 9 * 60))

        val overnight = FocusSchedule(
            name = "Night Wind-Down",
            startMinutes = 22 * 60,
            endMinutes = 7 * 60,
            daysOfWeek = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"),
            enabled = true,
        )
        assertTrue(overnight.isActiveAt("MON", 23 * 60))
        assertTrue(overnight.isActiveAt("TUE", 3 * 60))
        assertFalse(overnight.isActiveAt("TUE", 14 * 60))
    }

    @Test
    fun `launch gate enforces focus lock, schedule lock, daily budget, intention pause, and temporary pass`() {
        val igRule = AppRestrictionRule(
            id = "r1",
            packageName = "com.instagram.android",
            appLabel = "Instagram",
            category = RestrictedAppCategory.SOCIAL.name,
            dailyLimitMinutes = 20,
            blockDuringFocus = true,
            requireIntentionPause = true,
            pauseSeconds = 15,
            hiddenFromHome = true,
        )

        // 1. Active Pomodoro hard blocks
        val duringFocus = FocusDeviceManager.evaluateLaunchGate(
            rule = igRule,
            isFocusSessionActive = true,
            activeSchedules = emptyList(),
            usedMinutesToday = 0,
            bypassedUntilMillis = null,
        )
        assertTrue(duringFocus is AppLaunchGateDecision.HardBlocked)

        // 2. Active Focus Schedule hard blocks
        val activeSched = FocusSchedule(name = "Morning Deep Work", startMinutes = 480, endMinutes = 690, enabled = true)
        val duringSchedule = FocusDeviceManager.evaluateLaunchGate(
            rule = igRule,
            isFocusSessionActive = false,
            activeSchedules = listOf(activeSched),
            usedMinutesToday = 5,
            bypassedUntilMillis = null,
        )
        assertTrue(duringSchedule is AppLaunchGateDecision.HardBlocked)

        // 3. Budget exhausted hard blocks
        val overBudget = FocusDeviceManager.evaluateLaunchGate(
            rule = igRule,
            isFocusSessionActive = false,
            activeSchedules = emptyList(),
            usedMinutesToday = 22,
            bypassedUntilMillis = null,
        )
        assertTrue(overBudget is AppLaunchGateDecision.HardBlocked)

        // 4. Outside focus & within budget requires Intention Pause
        val needsPause = FocusDeviceManager.evaluateLaunchGate(
            rule = igRule,
            isFocusSessionActive = false,
            activeSchedules = emptyList(),
            usedMinutesToday = 8,
            bypassedUntilMillis = null,
        )
        assertTrue(needsPause is AppLaunchGateDecision.IntentionPauseRequired)
        assertEquals(12, (needsPause as AppLaunchGateDecision.IntentionPauseRequired).remainingBudgetMinutes)

        // 5. Valid temporary intention pass allows launch
        val now = 1_700_000_000_000L
        val allowedWithPass = FocusDeviceManager.evaluateLaunchGate(
            rule = igRule,
            isFocusSessionActive = false,
            activeSchedules = emptyList(),
            usedMinutesToday = 8,
            bypassedUntilMillis = now + 300_000L,
            nowMillis = now,
        )
        assertTrue(allowedWithPass is AppLaunchGateDecision.Allowed)
    }

    @Test
    fun `chief of staff prompt includes saved focus sessions and social media shield metrics`() {
        val ai = ChiefOfStaffAiService()
        val snapshot = NorthstarWorkspaceSnapshot(
            focusSessions = listOf(
                FocusSession(
                    id = "fs1",
                    title = "Thesis Writing",
                    focusMinutes = 50,
                    actualSeconds = 3000,
                    date = "2026-12-04",
                    completed = true,
                ),
            ),
            focusRules = listOf(
                AppRestrictionRule(
                    id = "r1",
                    packageName = "com.instagram.android",
                    appLabel = "Instagram",
                    dailyLimitMinutes = 15,
                    blockedAttempts = 4,
                ),
            ),
        )
        val prompt = ai.buildGroundedContextPrompt(snapshot, "2026-12-04")
        assertTrue(prompt.contains("Today's Logged Deep Focus: 50m"))
        assertTrue(prompt.contains("Instagram"))
        assertTrue(prompt.contains("BlockedAttempts: 4"))
    }
}
