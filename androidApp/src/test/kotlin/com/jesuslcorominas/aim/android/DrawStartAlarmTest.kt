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
    fun noticeOncePerDraw() {
        assertTrue(DrawStartAlarm.shouldNotify(notifiedYear = null, year = 2027))
        assertTrue(DrawStartAlarm.shouldNotify(notifiedYear = 2026, year = 2027))
        assertFalse(DrawStartAlarm.shouldNotify(notifiedYear = 2027, year = 2027))
    }
}
