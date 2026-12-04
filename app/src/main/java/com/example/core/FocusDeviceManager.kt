package com.example.core

import android.app.AppOpsManager
import android.app.NotificationManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.example.data.model.AppLaunchGateDecision
import com.example.data.model.AppRestrictionRule
import com.example.data.model.FocusSchedule
import com.example.data.model.InstalledAppInfo
import com.example.data.model.RestrictedAppCategory
import java.util.Calendar

data class DeviceFocusCapabilities(
    val isDefaultHomeLauncher: Boolean = false,
    val hasUsageAccess: Boolean = false,
    val hasDndAccess: Boolean = false,
    val isDndActive: Boolean = false,
)

object FocusDeviceManager {

    private val socialKeywords = listOf(
        "instagram", "tiktok", "musically", "twitter", "x.android", "facebook",
        "katana", "snapchat", "reddit", "threads", "barcelona", "pinterest",
        "linkedin", "tumblr", "mastodon", "bsky", "telegram", "whatsapp",
    )

    private val videoKeywords = listOf(
        "youtube", "netflix", "twitch", "hulu", "disney", "primevideo", "avod", "vimeo",
    )

    private val gamingKeywords = listOf(
        "game", "supercell", "roblox", "pubg", "minecraft", "ea.", "activision", "riotgames",
    )

    private val newsKeywords = listOf(
        "news", "flipboard", "substack", "medium", "quora",
    )

    fun detectCategory(packageName: String): Pair<Boolean, RestrictedAppCategory> {
        val pkg = packageName.lowercase()
        return when {
            socialKeywords.any { it in pkg } -> true to RestrictedAppCategory.SOCIAL
            videoKeywords.any { it in pkg } -> true to RestrictedAppCategory.VIDEO
            gamingKeywords.any { it in pkg } -> true to RestrictedAppCategory.GAMING
            newsKeywords.any { it in pkg } -> true to RestrictedAppCategory.NEWS
            else -> false to RestrictedAppCategory.OTHER
        }
    }

    fun inspectCapabilities(context: Context): DeviceFocusCapabilities {
        val hasUsage = hasUsageStatsPermission(context)
        val hasDnd = hasDndPolicyAccess(context)
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        val dndActive = if (hasDnd && nm != null) {
            nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL
        } else {
            false
        }
        return DeviceFocusCapabilities(
            isDefaultHomeLauncher = isDefaultHomeLauncher(context),
            hasUsageAccess = hasUsage,
            hasDndAccess = hasDnd,
            isDndActive = dndActive,
        )
    }

    fun isDefaultHomeLauncher(context: Context): Boolean {
        return try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.resolveActivity(
                    intent,
                    PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved?.activityInfo?.packageName == context.packageName
        } catch (_: Exception) {
            false
        }
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        return try {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName,
                )
            }
            mode == AppOpsManager.MODE_ALLOWED
        } catch (_: Exception) {
            false
        }
    }

    fun hasDndPolicyAccess(context: Context): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.isNotificationPolicyAccessGranted == true
        } catch (_: Exception) {
            false
        }
    }

    fun setDoNotDisturbEnabled(context: Context, enabled: Boolean): Boolean {
        return try {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return false
            if (!nm.isNotificationPolicyAccessGranted) return false
            val filter = if (enabled) {
                NotificationManager.INTERRUPTION_FILTER_PRIORITY
            } else {
                NotificationManager.INTERRUPTION_FILTER_ALL
            }
            nm.setInterruptionFilter(filter)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun queryTodayUsageMinutes(context: Context): Map<String, Int> {
        if (!hasUsageStatsPermission(context)) return emptyMap()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return emptyMap()
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val now = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, now)
            if (stats.isNullOrEmpty()) return emptyMap()

            val aggregated = mutableMapOf<String, Long>()
            stats.forEach { entry ->
                val ms = entry.totalTimeInForeground
                if (ms > 0L) {
                    aggregated[entry.packageName] = (aggregated[entry.packageName] ?: 0L) + ms
                }
            }
            aggregated.mapValues { (_, ms) -> (ms / 60_000L).toInt() }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun queryLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val usageMap = queryTodayUsageMinutes(context)
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(launcherIntent, PackageManager.ResolveInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(launcherIntent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        return resolved
            .asSequence()
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty().ifBlank { pkg }
                val (distracting, category) = detectCategory(pkg)
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    isLikelyDistracting = distracting,
                    suggestedCategory = category,
                    todayUsageMinutes = usageMap[pkg] ?: 0,
                )
            }
            .distinctBy { it.packageName }
            .sortedWith(
                compareByDescending<InstalledAppInfo> { it.isLikelyDistracting }
                    .thenBy { it.label.lowercase() },
            )
            .toList()
    }

    fun launchExternalApp(context: Context, packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openHomeLauncherSettings(context: Context): Boolean = openSystemSettings(
        context,
        Intent(Settings.ACTION_HOME_SETTINGS),
        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
    )

    fun openUsageAccessSettings(context: Context): Boolean = openSystemSettings(
        context,
        Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    fun openDndPolicySettings(context: Context): Boolean = openSystemSettings(
        context,
        Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
        Intent(Settings.ACTION_SETTINGS),
    )

    private fun openSystemSettings(context: Context, primary: Intent, fallback: Intent): Boolean {
        return try {
            primary.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(primary)
            true
        } catch (_: Exception) {
            try {
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(fallback)
                true
            } catch (_: Exception) {
                false
            }
        }
    }

    fun currentDayCode(cal: Calendar = Calendar.getInstance()): String = when (cal.get(Calendar.DAY_OF_WEEK)) {
        Calendar.MONDAY -> "MON"
        Calendar.TUESDAY -> "TUE"
        Calendar.WEDNESDAY -> "WED"
        Calendar.THURSDAY -> "THU"
        Calendar.FRIDAY -> "FRI"
        Calendar.SATURDAY -> "SAT"
        else -> "SUN"
    }

    fun currentMinuteOfDay(cal: Calendar = Calendar.getInstance()): Int =
        cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

    /**
     * Pure deterministic gate evaluator used by both the Minimalist Home Launcher and Focus Shield.
     */
    fun evaluateLaunchGate(
        rule: AppRestrictionRule?,
        isFocusSessionActive: Boolean,
        activeSchedules: List<FocusSchedule>,
        usedMinutesToday: Int,
        bypassedUntilMillis: Long?,
        nowMillis: Long = System.currentTimeMillis(),
    ): AppLaunchGateDecision {
        if (rule == null) return AppLaunchGateDecision.Allowed

        // Active temporary intention pass still valid (outside hard focus lock)
        val hasActivePass = bypassedUntilMillis != null && bypassedUntilMillis > nowMillis

        // 1. Active Pomodoro / Deep Focus session hard lock
        if (isFocusSessionActive && rule.blockDuringFocus) {
            return AppLaunchGateDecision.HardBlocked(
                reason = "Blocked while your Deep Focus session is active. Finish your sprint first.",
                rule = rule,
            )
        }

        // 2. Active recurring Focus Schedule hard lock
        val activeSchedule = activeSchedules.firstOrNull { it.enabled }
        if (activeSchedule != null && rule.blockDuringFocus) {
            val range = DateUtils.formatMinutes(activeSchedule.startMinutes) +
                " – " + DateUtils.formatMinutes(activeSchedule.endMinutes)
            return AppLaunchGateDecision.HardBlocked(
                reason = "Locked by schedule \"${activeSchedule.name}\" ($range).",
                rule = rule,
            )
        }

        // 3. Zero daily budget = permanently blocked
        if (rule.dailyLimitMinutes == 0) {
            return AppLaunchGateDecision.HardBlocked(
                reason = "${rule.appLabel} is set to 0 min/day (Total Lock). Edit its rule in Focus Shield to change.",
                rule = rule,
            )
        }

        // 4. Daily usage budget exhausted (when Usage Access reports >= limit)
        if (usedMinutesToday >= rule.dailyLimitMinutes) {
            return AppLaunchGateDecision.HardBlocked(
                reason = "Daily budget reached (${usedMinutesToday}m / ${rule.dailyLimitMinutes}m used today).",
                rule = rule,
            )
        }

        // 5. Intentional friction pause before opening restricted app
        if (rule.requireIntentionPause && !hasActivePass) {
            val remaining = (rule.dailyLimitMinutes - usedMinutesToday).coerceAtLeast(0)
            return AppLaunchGateDecision.IntentionPauseRequired(
                rule = rule,
                usedMinutesToday = usedMinutesToday,
                remainingBudgetMinutes = remaining,
            )
        }

        return AppLaunchGateDecision.Allowed
    }
}
