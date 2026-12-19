package com.kaisarnajar.secondbrain.util

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class DateLabelsTest {

    private fun at(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0) =
        Calendar.getInstance().apply { set(year, month - 1, day, hour, minute, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis

    private val now = at(2026, 12, 19, 16, 30)

    @Test
    fun recent() {
        assertEquals("Just now", DateLabels.relative(now - 10_000, now, Locale.US))
        assertEquals("5 min ago", DateLabels.relative(now - 5 * 60_000, now, Locale.US))
    }

    @Test
    fun todayYesterdayAndOlder() {
        assertEquals("Today, 9:05 am", DateLabels.relative(at(2026, 12, 19, 9, 5), now, Locale.US))
        assertEquals("Yesterday", DateLabels.relative(at(2026, 12, 18, 23), now, Locale.US))
        assertEquals("Dec 2", DateLabels.relative(at(2026, 12, 2, 10), now, Locale.US))
        assertEquals("Mar 4, 2025", DateLabels.relative(at(2025, 3, 4, 10), now, Locale.US))
    }

    @Test
    fun greetingByHour() {
        assertEquals("Good morning", DateLabels.greeting(at(2026, 12, 19, 8)))
        assertEquals("Good afternoon", DateLabels.greeting(at(2026, 12, 19, 13)))
        assertEquals("Good evening", DateLabels.greeting(at(2026, 12, 19, 21)))
    }
}
