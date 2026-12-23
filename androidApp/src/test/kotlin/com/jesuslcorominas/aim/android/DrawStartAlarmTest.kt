package com.jesuslcorominas.aim.android

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawStartAlarmTest {
    private val start = 1_829_462_400_000L // 22-12-2027 08:00 UTC (9:00 in Madrid).
    private val minute = 60_000L
    private val margin = 5 * minute

    @Test
    fun inexactWindowEndsAtDrawStart() {
        val leads = listOf(5 * minute, 8 * minute + 32_000L, 120 * minute, 3 * 1_440 * minute, 200 * 1_440 * minute)
        for (lead in leads) {
            val now = start - lead
            val trigger = DrawStartAlarm.inexactTrigger(now, start)
            val windowEnd = trigger + DrawStartAlarm.systemWindow(trigger - now)
            assertTrue(trigger >= now, "trigger before now for lead $lead")
            assertTrue(windowEnd in start..start + margin, "window ends at $windowEnd for lead $lead")
        }
        assertEquals(start, DrawStartAlarm.inexactTrigger(start - 5 * minute, start))
    }

    @Test
    fun sixMinutesOrLessGoesAtTheStart() {
        val threshold = 6 * minute
        assertEquals(start, DrawStartAlarm.inexactTrigger(start - threshold, start))
        assertEquals(start, DrawStartAlarm.inexactTrigger(start - (threshold - 1), start))
        val justOver = start - (threshold + 1)
        val trigger = DrawStartAlarm.inexactTrigger(justOver, start)
        assertTrue(trigger < start, "with 6 min + 1 ms left the trigger goes before the start")
        assertWindowEndsAtStart(justOver)
    }

    @Test
    fun windowCapOfOneHourSwitchesTheBranch() {
        val hour = 60 * minute
        // Below 140 min ahead the window (0.75 x) fits under the cap: the trigger follows the formula.
        val below = start - (140 * minute - 1)
        assertTrue(DrawStartAlarm.inexactTrigger(below, start) > start - hour)
        // Above it the window is capped at one hour: the trigger is one hour before the start. The formula
        // rounds up by a couple of milliseconds, so the switch comes that much after 140 min exactly.
        val above = start - (140 * minute + 10)
        assertEquals(start - hour, DrawStartAlarm.inexactTrigger(above, start))
        assertEquals(start - hour, DrawStartAlarm.inexactTrigger(start - 3 * hour, start))
        for (now in listOf(below, start - 140 * minute, start - (140 * minute + 1), above)) assertWindowEndsAtStart(now)
    }

    private fun assertWindowEndsAtStart(now: Long) {
        val trigger = DrawStartAlarm.inexactTrigger(now, start)
        val windowEnd = trigger + DrawStartAlarm.systemWindow(trigger - now)
        assertTrue(trigger >= now, "trigger before now for ${start - now} ms ahead")
        assertTrue(windowEnd in start..start + margin, "window ends at $windowEnd for ${start - now} ms ahead")
    }

    @Test
    fun noticeOncePerDraw() {
        assertTrue(DrawStartAlarm.shouldNotify(notifiedYear = null, year = 2027))
        assertTrue(DrawStartAlarm.shouldNotify(notifiedYear = 2026, year = 2027))
        assertFalse(DrawStartAlarm.shouldNotify(notifiedYear = 2027, year = 2027))
    }
}
