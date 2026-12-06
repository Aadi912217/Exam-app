package com.azanahmed.cadreprep.core.common

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * API-24-compatible Asia/Karachi (PKT, UTC+5) calendar utility.
 * Uses explicit Asia/Karachi TimeZone to keep streaks, daily goals, Daily Challenge date keys,
 * and Analytics date grouping deterministic across device timezones.
 */
object KarachiTime {
    const val ZONE_ID_NAME = "Asia/Karachi"
    const val MILLIS_PER_DAY = 86_400_000L

    private fun timeZone(): TimeZone = TimeZone.getTimeZone(ZONE_ID_NAME)

    fun dateKeyForEpochMs(epochMs: Long): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = timeZone()
        }
        return formatter.format(Date(epochMs))
    }

    fun startOfDayEpochMs(epochMs: Long): Long {
        val cal = Calendar.getInstance(timeZone(), Locale.US).apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /**
     * Returns the start of day in Asia/Karachi for [windowDays] inclusive of today.
     * Example: windowDays = 7 returns start of day 6 days before today (covering 7 calendar days).
     */
    fun windowStartEpochMs(nowEpochMs: Long, windowDays: Int): Long {
        require(windowDays >= 1) { "windowDays must be >= 1" }
        val cal = Calendar.getInstance(timeZone(), Locale.US).apply {
            timeInMillis = startOfDayEpochMs(nowEpochMs)
            add(Calendar.DAY_OF_YEAR, -(windowDays - 1))
        }
        return cal.timeInMillis
    }

    fun shiftDateKey(dateKey: String, deltaDays: Int): String {
        val parts = parseDateKeyParts(dateKey)
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(parts.first, parts.second - 1, parts.third, 12, 0, 0)
            add(Calendar.DAY_OF_YEAR, deltaDays)
        }
        return String.format(
            Locale.US,
            "%04d-%02d-%02d",
            cal.get(Calendar.YEAR),
            cal.get(Calendar.MONTH) + 1,
            cal.get(Calendar.DAY_OF_MONTH),
        )
    }

    fun epochDayFromDateKey(dateKey: String): Long {
        val parts = parseDateKeyParts(dateKey)
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(parts.first, parts.second - 1, parts.third, 0, 0, 0)
        }
        return cal.timeInMillis / MILLIS_PER_DAY
    }

    fun recentDateKeys(nowEpochMs: Long, days: Int): List<String> {
        require(days >= 1) { "days must be >= 1" }
        val todayKey = dateKeyForEpochMs(nowEpochMs)
        return (-(days - 1)..0).map { offset -> shiftDateKey(todayKey, offset) }
    }

    fun shortLabelForDateKey(dateKey: String): String {
        val parts = parseDateKeyParts(dateKey)
        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            clear()
            set(parts.first, parts.second - 1, parts.third, 12, 0, 0)
        }
        val formatter = SimpleDateFormat("dd MMM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(cal.time)
    }

    private fun parseDateKeyParts(dateKey: String): Triple<Int, Int, Int> {
        val tokens = dateKey.split("-")
        require(tokens.size == 3) { "Invalid dateKey format: $dateKey" }
        val year = tokens[0].toInt()
        val month = tokens[1].toInt()
        val day = tokens[2].toInt()
        require(month in 1..12 && day in 1..31) { "Invalid dateKey values: $dateKey" }
        return Triple(year, month, day)
    }
}
