package com.teamfund.manager.core.util

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

object DateTimeUtils {

    private val dayMonth = DateTimeFormatter.ofPattern("d MMM")
    private val dayMonthYear = DateTimeFormatter.ofPattern("d MMM yyyy")
    private val weekday = DateTimeFormatter.ofPattern("EEEE d MMM")
    private val timeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    private val monthYearFormatter = DateTimeFormatter.ofPattern("MMMM yyyy")
    private val monthFormatter = DateTimeFormatter.ofPattern("MMMM")

    /** "Today", "Yesterday", "6 Dec", or "6 Dec 2025" for another year. */
    fun formatDate(timestamp: Long): String {
        val date = toLocalDate(timestamp)
        val today = LocalDate.now()
        return when {
            date == today -> "Today"
            date == today.minusDays(1) -> "Yesterday"
            date.year == today.year -> date.format(dayMonth)
            else -> date.format(dayMonthYear)
        }
    }

    /** "Sunday 20 Dec". */
    fun formatWeekday(timestamp: Long): String = toLocalDate(timestamp).format(weekday)

    fun formatTime(timestamp: Long): String =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(timeFormatter)

    /** "December", with the year when it is not this one. */
    fun formatMonth(month: YearMonth): String =
        month.format(if (month.year == LocalDate.now().year) monthFormatter else monthYearFormatter)

    /** "Today", "Tomorrow" or "In 6 days". */
    fun formatDaysAway(timestamp: Long): String =
        when (val days = ChronoUnit.DAYS.between(LocalDate.now(), toLocalDate(timestamp))) {
            0L -> "Today"
            1L -> "Tomorrow"
            else -> "In $days days"
        }

    /** Moves [timestamp] to the day of [dayMillis] and keeps its time. */
    fun withDate(timestamp: Long, dayMillis: Long): Long {
        val zone = ZoneId.systemDefault()
        val time = Instant.ofEpochMilli(timestamp).atZone(zone).toLocalTime()
        return toLocalDate(dayMillis).atTime(time).atZone(zone).toInstant().toEpochMilli()
    }

    /** Material DatePicker uses UTC midnight; convert to local start-of-day millis. */
    fun utcPickerMillisToLocal(utcMillis: Long): Long {
        val localDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return localDate.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /** Convert local timestamp to UTC midnight for Material DatePicker. */
    fun localMillisToUtcPicker(localMillis: Long): Long {
        val localDate = Instant.ofEpochMilli(localMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return localDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    fun toYearMonth(timestamp: Long): YearMonth =
        YearMonth.from(Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()))

    fun toLocalDate(timestamp: Long): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()

    fun isBeforeToday(timestamp: Long): Boolean = toLocalDate(timestamp).isBefore(LocalDate.now())

}
