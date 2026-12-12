package com.example.utils

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object DateTimeUtils {

    private val shortDateFormatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
    private val monthDayFormatter = SimpleDateFormat("MMM d", Locale.US)

    /**
     * Computes a monthly membership cycle anchored to the actual payment date.
     * Example: Payment on Dec 4 -> cycle runs Dec 4 to Jan 4.
     */
    fun calculateCycleFromPaymentDate(year: Int, monthOneBased: Int, dayOfMonth: Int): Pair<String, String> {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, monthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return shortDateFormatter.format(startCal.time) to shortDateFormatter.format(endCal.time)
    }

    fun formatCycleWindow(startYear: Int, startMonthOneBased: Int, startDay: Int): String {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, startYear)
            set(Calendar.MONTH, startMonthOneBased - 1)
            set(Calendar.DAY_OF_MONTH, startDay)
        }
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        return "${monthDayFormatter.format(startCal.time)} – ${shortDateFormatter.format(endCal.time)}"
    }

    /**
     * Formats UTC midnight millis from Material 3 DatePicker without local-timezone day shift.
     */
    fun formatUtcPickerDate(utcMillis: Long): String {
        val utcFmt = SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return utcFmt.format(java.util.Date(utcMillis))
    }

    fun addOneMonthUtcMillis(utcMillis: Long): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
            add(Calendar.MONTH, 1)
        }
        return cal.timeInMillis
    }

    fun parseShortDateToUtcPickerMillis(label: String): Long? {
        val parsed = runCatching {
            SimpleDateFormat("MMM d, yyyy", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }.parse(label.trim())
        }.getOrNull() ?: return null
        return parsed.time
    }

    fun greetingForHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..21 -> "Good Evening"
        else -> "Late Night Grind"
    }

    fun formatChatTime(millis: Long): String {
        if (millis <= 0L) return ""
        val nowCal = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { timeInMillis = millis }
        val sameDay = nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
        val pattern = if (sameDay) "h:mm a" else "MMM d, h:mm a"
        return SimpleDateFormat(pattern, Locale.US).format(java.util.Date(millis))
    }

    fun formatChatBubbleTime(millis: Long): String {
        if (millis <= 0L) return ""
        return SimpleDateFormat("h:mm a", Locale.US).format(java.util.Date(millis))
    }

    fun isSameCalendarDay(millisA: Long, millisB: Long): Boolean {
        if (millisA <= 0L || millisB <= 0L) return false
        val calA = Calendar.getInstance().apply { timeInMillis = millisA }
        val calB = Calendar.getInstance().apply { timeInMillis = millisB }
        return calA.get(Calendar.YEAR) == calB.get(Calendar.YEAR) &&
            calA.get(Calendar.DAY_OF_YEAR) == calB.get(Calendar.DAY_OF_YEAR)
    }

    fun formatChatDateHeader(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return ""
        if (isSameCalendarDay(millis, nowMillis)) return "Today"
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (isSameCalendarDay(millis, yesterdayCal.timeInMillis)) return "Yesterday"
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val msgCal = Calendar.getInstance().apply { timeInMillis = millis }
        val pattern = if (nowCal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR)) {
            "EEE, MMM d"
        } else {
            "MMM d, yyyy"
        }
        return SimpleDateFormat(pattern, Locale.US).format(java.util.Date(millis))
    }

    fun formatChatHubTime(millis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (millis <= 0L) return ""
        val diffMs = (nowMillis - millis).coerceAtLeast(0L)
        if (diffMs < 60_000L) return "Now"
        if (isSameCalendarDay(millis, nowMillis)) {
            return SimpleDateFormat("h:mm a", Locale.US).format(java.util.Date(millis))
        }
        val yesterdayCal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, -1)
        }
        if (isSameCalendarDay(millis, yesterdayCal.timeInMillis)) return "Yesterday"
        return SimpleDateFormat("MMM d", Locale.US).format(java.util.Date(millis))
    }
}
