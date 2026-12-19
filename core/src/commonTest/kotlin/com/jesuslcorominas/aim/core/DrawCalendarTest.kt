package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class DrawCalendarTest {
    private fun year(iso: String) = DrawCalendar.drawYear(Instant.parse(iso).toEpochMilliseconds())

    @Test
    fun decemberBelongsToThatYearsDraw() {
        assertEquals(2026, year("2026-12-22T09:00:00Z"))
        assertEquals(2026, year("2026-07-01T00:00:00Z"))
    }

    @Test
    fun firstHalfOfTheYearStillShowsLastDecember() {
        assertEquals(2025, year("2026-01-05T10:00:00Z"))
        assertEquals(2025, year("2026-06-30T23:59:59Z"))
        assertEquals(2023, year("2024-02-29T12:00:00Z"))
    }

    @Test
    fun worksBeforeTheEpoch() {
        assertEquals(1969, year("1969-12-22T09:00:00Z"))
    }
}
