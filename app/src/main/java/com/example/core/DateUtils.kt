package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateUtils {
    private val isoFormat: SimpleDateFormat
        get() = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private val readableDayFormat: SimpleDateFormat
        get() = SimpleDateFormat("EEE, MMM d", Locale.US)

    private val fullHeaderFormat: SimpleDateFormat
        get() = SimpleDateFormat("EEEE, MMMM d", Locale.US)

    private val shortWeekdayFormat: SimpleDateFormat
        get() = SimpleDateFormat("EEE", Locale.US)

    fun todayIso(nowMillis: Long = System.currentTimeMillis()): String =
        isoFormat.format(Date(nowMillis))

    fun fullDateHeader(nowMillis: Long = System.currentTimeMillis()): String =
        fullHeaderFormat.format(Date(nowMillis))

    fun greetingForHour(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String =
        when (hourOfDay) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }

    fun shiftIsoDate(isoDate: String, daysDelta: Int): String {
        val parsed = parseIsoDate(isoDate) ?: Date()
        val cal = Calendar.getInstance().apply {
            time = parsed
            add(Calendar.DAY_OF_YEAR, daysDelta)
        }
        return isoFormat.format(cal.time)
    }

    fun nextRecurrenceDate(baseIsoDate: String, recurrence: String): String {
        val start = if (baseIsoDate.isNotBlank() && isValidIsoDate(baseIsoDate)) baseIsoDate else todayIso()
        return when (recurrence) {
            "DAILY" -> shiftIsoDate(start, 1)
            "WEEKLY" -> shiftIsoDate(start, 7)
            "MONTHLY" -> {
                val parsed = parseIsoDate(start) ?: Date()
                val cal = Calendar.getInstance().apply {
                    time = parsed
                    add(Calendar.MONTH, 1)
                }
                isoFormat.format(cal.time)
            }
            else -> start
        }
    }

    fun isValidIsoDate(value: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(value)) return false
        return parseIsoDate(value) != null
    }

    fun parseIsoDate(value: String): Date? {
        if (value.isBlank()) return null
        return try {
            val fmt = isoFormat.apply { isLenient = false }
            fmt.parse(value)
        } catch (_: Exception) {
            null
        }
    }

    fun daysBetween(fromIso: String, toIso: String): Int? {
        val from = parseIsoDate(fromIso) ?: return null
        val to = parseIsoDate(toIso) ?: return null
        val diffMillis = to.time - from.time
        return (diffMillis / (24L * 60L * 60L * 1000L)).toInt()
    }

    fun relativeDateLabel(dueIso: String, todayIso: String = todayIso()): String {
        if (dueIso.isBlank()) return "No deadline"
        val delta = daysBetween(todayIso, dueIso) ?: return dueIso
        return when {
            delta < -1 -> "${-delta}d overdue"
            delta == -1 -> "Yesterday"
            delta == 0 -> "Due today"
            delta == 1 -> "Tomorrow"
            delta in 2..7 -> "In ${delta}d"
            else -> formatReadableDate(dueIso)
        }
    }

    fun formatReadableDate(isoDate: String): String {
        val date = parseIsoDate(isoDate) ?: return isoDate
        return readableDayFormat.format(date)
    }

    fun shortWeekday(isoDate: String): String {
        val date = parseIsoDate(isoDate) ?: return ""
        return shortWeekdayFormat.format(date)
    }

    fun dayOfMonth(isoDate: String): String {
        val parts = isoDate.split("-")
        return parts.getOrNull(2)?.trimStart('0')?.ifEmpty { "0" } ?: ""
    }

    fun formatMinutes(minutesFromMidnight: Int): String {
        val clamped = minutesFromMidnight.coerceIn(0, 1439)
        val hours = clamped / 60
        val mins = clamped % 60
        return String.format(Locale.US, "%02d:%02d", hours, mins)
    }

    fun formatTimeRange(startMinutes: Int, durationMinutes: Int): String {
        val end = (startMinutes + durationMinutes).coerceAtMost(1439)
        return "${formatMinutes(startMinutes)} – ${formatMinutes(end)}"
    }

    fun formatDuration(minutes: Int): String {
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun weekDatesAround(centerIso: String): List<String> =
        (-2..4).map { offset -> shiftIsoDate(centerIso, offset) }
}
