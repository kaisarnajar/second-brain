package com.kaisarnajar.secondbrain.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Friendly dates for cards: "Just now", "Today, 4:08 pm", "Yesterday", "Dec 18", "Dec 18, 2025". */
object DateLabels {

    fun relative(timeMillis: Long, nowMillis: Long = System.currentTimeMillis(), locale: Locale = Locale.getDefault()): String {
        val diff = nowMillis - timeMillis
        if (diff in 0 until 60_000) return "Just now"
        if (diff in 60_000 until 3_600_000) return "${diff / 60_000} min ago"

        val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val then = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        val dayDiff = daysBetween(then, now)
        val date = Date(timeMillis)
        return when {
            dayDiff == 0 -> "Today, " + SimpleDateFormat("h:mm a", locale).format(date).lowercase(locale)
            dayDiff == 1 -> "Yesterday"
            sameYear -> SimpleDateFormat("MMM d", locale).format(date)
            else -> SimpleDateFormat("MMM d, yyyy", locale).format(date)
        }
    }

    /** "Good morning" / "Good afternoon" / "Good evening" for the home header. */
    fun greeting(nowMillis: Long = System.currentTimeMillis()): String {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMillis }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..11 -> "Good morning"
            in 12..16 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    private fun daysBetween(from: Calendar, to: Calendar): Int {
        fun startOfDay(c: Calendar) = (c.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return ((startOfDay(to) - startOfDay(from)) / 86_400_000L).toInt()
    }
}
