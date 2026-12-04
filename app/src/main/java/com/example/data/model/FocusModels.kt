package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class FocusPreset(
    val label: String,
    val shortLabel: String,
    val focusMinutes: Int,
    val breakMinutes: Int,
) {
    CLASSIC_25_5("Pomodoro 25 / 5", "25/5", 25, 5),
    DEEP_50_10("Deep Work 50 / 10", "50/10", 50, 10),
    ULTRA_90_20("Ultradian 90 / 20", "90/20", 90, 20),
    CUSTOM("Custom Sprint", "Custom", 45, 10);

    companion object {
        fun fromRaw(raw: String): FocusPreset =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: CLASSIC_25_5
    }
}

enum class RestrictedAppCategory(val label: String) {
    SOCIAL("Social Media"),
    VIDEO("Video & Reels"),
    GAMING("Gaming"),
    NEWS("News & Feeds"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String): RestrictedAppCategory =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: SOCIAL
    }
}

@Keep
@IgnoreExtraProperties
data class FocusSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val preset: String = FocusPreset.CLASSIC_25_5.name,
    val focusMinutes: Int = 25,
    val actualSeconds: Int = 0,
    val date: String = "",
    val linkedTaskId: String = "",
    val linkedBlockId: String = "",
    val completed: Boolean = true,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val presetEnum: FocusPreset get() = FocusPreset.fromRaw(preset)
    val loggedMinutes: Int get() = (actualSeconds / 60).coerceAtLeast(if (completed) focusMinutes else 0)
}

@Keep
@IgnoreExtraProperties
data class AppRestrictionRule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val packageName: String = "",
    val appLabel: String = "",
    val category: String = RestrictedAppCategory.SOCIAL.name,
    val dailyLimitMinutes: Int = 20,
    val blockDuringFocus: Boolean = true,
    val requireIntentionPause: Boolean = true,
    val pauseSeconds: Int = 15,
    val hiddenFromHome: Boolean = true,
    val pinnedEssential: Boolean = false,
    val blockedAttempts: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: RestrictedAppCategory get() = RestrictedAppCategory.fromRaw(category)
    val isRestricted: Boolean get() = blockDuringFocus || requireIntentionPause || dailyLimitMinutes == 0 || hiddenFromHome
}

@Keep
@IgnoreExtraProperties
data class FocusSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val startMinutes: Int = 480,
    val endMinutes: Int = 690,
    val daysOfWeek: List<String> = listOf("MON", "TUE", "WED", "THU", "FRI"),
    val strictMode: Boolean = true,
    val autoDnd: Boolean = true,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isActiveAt(dayCode: String, minuteOfDay: Int): Boolean {
        if (!enabled) return false
        if (daysOfWeek.isNotEmpty() && dayCode !in daysOfWeek) return false
        return if (startMinutes <= endMinutes) {
            minuteOfDay in startMinutes until endMinutes
        } else {
            // Overnight schedule such as 22:00 - 07:00
            minuteOfDay >= startMinutes || minuteOfDay < endMinutes
        }
    }
}

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isLikelyDistracting: Boolean,
    val suggestedCategory: RestrictedAppCategory,
    val todayUsageMinutes: Int = 0,
)

data class FocusTimerState(
    val preset: FocusPreset = FocusPreset.CLASSIC_25_5,
    val focusMinutes: Int = 25,
    val breakMinutes: Int = 5,
    val remainingSeconds: Int = 25 * 60,
    val totalSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false,
    val isBreakPhase: Boolean = false,
    val strictMode: Boolean = true,
    val autoDnd: Boolean = false,
    val sessionTitle: String = "Deep Focus Sprint",
    val linkedTaskId: String = "",
    val linkedTaskTitle: String = "",
    val elapsedFocusSeconds: Int = 0,
) {
    val isSessionActive: Boolean get() = (isRunning || isPaused) && !isBreakPhase
    val progressFraction: Float
        get() = if (totalSeconds <= 0) 0f else ((totalSeconds - remainingSeconds).toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
}

sealed interface AppLaunchGateDecision {
    data object Allowed : AppLaunchGateDecision
    data class HardBlocked(
        val reason: String,
        val rule: AppRestrictionRule,
    ) : AppLaunchGateDecision

    data class IntentionPauseRequired(
        val rule: AppRestrictionRule,
        val usedMinutesToday: Int,
        val remainingBudgetMinutes: Int?,
    ) : AppLaunchGateDecision
}

enum class WallpaperStyle(
    val title: String,
    val subtitle: String,
) {
    POLARIS_VOID("Polaris Void", "Deep navy cosmos with subtle gold compass meridian"),
    DEEP_HORIZON("Deep Horizon", "Calm architectural sky-blue atmospheric glow"),
    GOLD_MERIDIAN("Gold Meridian", "Executive obsidian navy with refined champagne rings"),
    OBSIDIAN_MINIMAL("Obsidian Zero", "AMOLED ultra-dark minimalist focus canvas"),
    CUSTOM_PHOTO("Custom Focus Tint", "Your photo from Photo Picker with dark focus overlay"),
}

enum class WallpaperTarget(val label: String) {
    HOME("Home Screen"),
    LOCK("Lock Screen"),
    BOTH("Home & Lock"),
}

object FocusDaysOfWeek {
    val all = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
    val weekdays = listOf("MON", "TUE", "WED", "THU", "FRI")
}
