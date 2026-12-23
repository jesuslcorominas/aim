package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

class DrawCalendarTest {
    private fun year(iso: String) = DrawCalendar.drawYear(Instant.parse(iso).toEpochMilliseconds())

    @Test
    fun decemberBelongsToThatYearsDraw() {
        assertEquals(2026, year("2026-12-22T09:00:00Z"))
        assertEquals(2026, year("2026-03-24T12:00:00Z"))
    }

    @Test
    fun lastDecemberCountsUntilThe23rdOfMarchInMadrid() {
        assertEquals(2025, year("2026-01-05T10:00:00Z"))
        listOf(2026, 2027, 2028, 2100).forEach {
            assertEquals(it - 1, year("$it-03-23T22:59:59Z"))
            assertEquals(it, year("$it-03-23T23:00:00Z"))
        }
        assertEquals(2023, year("2024-02-29T12:00:00Z"))
    }

    @Test
    fun theYearChangesNothingOnNewYearsEve() {
        assertEquals(2026, year("2026-12-31T22:59:59Z"))
        assertEquals(2026, year("2026-12-31T23:00:00Z"))
        assertEquals(2026, year("2027-01-01T00:00:00Z"))
    }

    @Test
    fun theLastStartedDrawIsTheOneOfDecemberUntilTheNextBegins() {
        fun started(iso: String) = DrawCalendar.lastStartedDrawYear(Instant.parse(iso).toEpochMilliseconds())
        assertEquals(2025, started("2026-12-22T07:59:59Z"))
        listOf("2026-12-22T08:00:00Z", "2027-03-01T10:00:00Z", "2027-05-10T10:00:00Z", "2027-12-22T07:59:59Z")
            .forEach { assertEquals(2026, started(it), it) }
    }

    @Test
    fun worksBeforeTheEpoch() {
        assertEquals(1969, year("1969-12-22T09:00:00Z"))
    }
}

class DrawStartTest {
    private fun millis(iso: String) = Instant.parse(iso).toEpochMilliseconds()

    @Test
    fun drawStartsOnTheTwentySecondAtNineInMadrid() {
        assertEquals(millis("2026-12-22T08:00:00Z"), DrawCalendar.drawStartEpochMillis(2026))
        assertEquals(millis("2024-12-22T08:00:00Z"), DrawCalendar.drawStartEpochMillis(2024))
        assertEquals(millis("1969-12-22T08:00:00Z"), DrawCalendar.drawStartEpochMillis(1969))
    }

    @Test
    fun upcomingStartUntilNineOnTheTwentySecond() {
        val start = millis("2026-12-22T08:00:00Z")
        assertEquals(start, DrawCalendar.upcomingDrawStart(millis("2026-08-01T00:00:00Z")))
        assertEquals(start, DrawCalendar.upcomingDrawStart(millis("2026-12-22T07:59:59Z")))
        assertEquals(null, DrawCalendar.upcomingDrawStart(start))
        assertEquals(null, DrawCalendar.upcomingDrawStart(millis("2026-12-23T12:00:00Z")))
    }

    @Test
    fun januaryLooksAtTheDrawThatAlreadyHappened() {
        assertEquals(null, DrawCalendar.upcomingDrawStart(millis("2027-01-10T12:00:00Z")))
    }
}

class AutoCheckEndTest {
    private fun millis(iso: String) = Instant.parse(iso).toEpochMilliseconds()

    @Test
    fun automaticChecksEndAtHalfPastTwoInMadrid() {
        assertEquals(millis("2026-12-22T13:30:00Z"), DrawCalendar.autoCheckEndEpochMillis(2026))
    }

    @Test
    fun overFromHalfPastTwoOnTheDot() {
        assertFalse(DrawCalendar.isAutoCheckOver(millis("2026-12-22T13:29:59Z")))
        assertTrue(DrawCalendar.isAutoCheckOver(millis("2026-12-22T13:30:00Z")))
    }

    @Test
    fun openBeforeTheEndAndOverUntilTheNextDraw() {
        assertFalse(DrawCalendar.isAutoCheckOver(millis("2026-11-15T10:00:00Z")))
        assertFalse(DrawCalendar.isAutoCheckOver(millis("2026-12-22T10:00:00Z")))
        assertTrue(DrawCalendar.isAutoCheckOver(millis("2026-12-23T09:00:00Z")))
        assertTrue(DrawCalendar.isAutoCheckOver(millis("2027-01-10T12:00:00Z")))
        assertFalse(DrawCalendar.isAutoCheckOver(millis("2027-03-23T23:00:00Z")))
    }
}
