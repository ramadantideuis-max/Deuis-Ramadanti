package com.example.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

object AttendanceDateUtils {
    private val indonesianLocale = Locale("id", "ID")

    fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String =
        formatDateKey(nowMs)

    fun currentMonthKey(nowMs: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMs))

    fun formatDateKey(epochMs: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))

    fun formatClockWithSeconds(epochMs: Long): String =
        SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(epochMs))

    fun formatClockShort(epochMs: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(epochMs))

    fun formatIndonesianFullDate(epochMs: Long): String =
        SimpleDateFormat("EEEE, d MMMM yyyy", indonesianLocale).format(Date(epochMs))

    fun formatShortDisplayDate(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return dateKey
        return SimpleDateFormat("d MMM yyyy", indonesianLocale).format(date)
    }

    fun formatDayOfWeek(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return ""
        return SimpleDateFormat("EEE", indonesianLocale).format(date)
    }

    fun formatDayNumber(dateKey: String): String {
        val date = parseDateKey(dateKey) ?: return "--"
        return SimpleDateFormat("dd", Locale.US).format(date)
    }

    fun formatMonthLabel(monthKey: String): String {
        val parser = SimpleDateFormat("yyyy-MM", Locale.US)
        val date = try {
            parser.parse(monthKey)
        } catch (_: Exception) {
            null
        } ?: return monthKey
        return SimpleDateFormat("MMMM yyyy", indonesianLocale).format(date)
    }

    fun shiftMonth(monthKey: String, deltaMonths: Int): String {
        val parser = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        val parsed = try {
            parser.parse(monthKey)
        } catch (_: Exception) {
            null
        }
        if (parsed != null) cal.time = parsed
        cal.add(Calendar.MONTH, deltaMonths)
        return parser.format(cal.time)
    }

    fun parseDateKey(dateKey: String): Date? {
        return try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                isLenient = false
            }.parse(dateKey)
        } catch (_: Exception) {
            null
        }
    }

    fun calculateDaysInclusive(startDateKey: String, endDateKey: String): Long {
        val start = parseDateKey(startDateKey)?.time ?: return 1L
        val end = parseDateKey(endDateKey)?.time ?: return 1L
        if (end < start) return 1L
        val diffDays = ((end - start) / (1000L * 60L * 60L * 24L)) + 1L
        return diffDays.coerceIn(1L, 90L)
    }

    fun greetingResId(hourOfDay: Int): String = when (hourOfDay) {
        in 4..10 -> "pagi"
        in 11..14 -> "siang"
        in 15..17 -> "sore"
        else -> "malam"
    }

    fun currentHourOfDay(epochMs: Long = System.currentTimeMillis()): Int {
        val cal = Calendar.getInstance()
        cal.timeInMillis = epochMs
        return cal.get(Calendar.HOUR_OF_DAY)
    }

    private fun parseMinutesOfDay(hhmm: String): Int? {
        val parts = hhmm.split(":")
        if (parts.size < 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    fun isLateCheckIn(checkInTime: String, shiftStart: String): Boolean {
        val inMin = parseMinutesOfDay(checkInTime) ?: return false
        val startMin = parseMinutesOfDay(shiftStart) ?: return false
        // Tolerance 5 minutes after shift start
        return inMin > startMin + 5
    }

    fun isEarlyCheckOut(checkOutTime: String, shiftEnd: String): Boolean {
        val outMin = parseMinutesOfDay(checkOutTime) ?: return false
        val endMin = parseMinutesOfDay(shiftEnd) ?: return false
        return outMin < endMin - 5
    }

    fun computeDurationMinutes(checkInEpochMs: Long, checkOutEpochMs: Long): Long {
        if (checkOutEpochMs <= checkInEpochMs) return 0L
        return max(0L, (checkOutEpochMs - checkInEpochMs) / 60_000L).coerceAtMost(1440L)
    }

    fun formatDuration(minutes: Long): String {
        val safe = max(0L, minutes)
        val hours = safe / 60L
        val mins = safe % 60L
        return when {
            hours == 0L -> "${mins}m"
            mins == 0L -> "${hours}j"
            else -> "${hours}j ${mins}m"
        }
    }

    fun formatLiveElapsed(checkInEpochMs: Long, nowMs: Long): String {
        val diffSec = max(0L, (nowMs - checkInEpochMs) / 1000L)
        val hours = diffSec / 3600L
        val minutes = (diffSec % 3600L) / 60L
        val seconds = diffSec % 60L
        return String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    fun isValidClockTimeFormat(value: String): Boolean =
        Regex("^([01][0-9]|2[0-3]):[0-5][0-9]$").matches(value)
}
