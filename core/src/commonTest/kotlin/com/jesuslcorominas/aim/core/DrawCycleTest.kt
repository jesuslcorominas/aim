package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.core.usecase.isWatchDue
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Instant

class DrawCycleTest {
    private fun millis(iso: String) = Instant.parse(iso).toEpochMilliseconds()

    private fun checkedAt(iso: String) =
        AppState(
            tickets = listOf(Ticket("90000", 2_000, 2_000, 2_000), Ticket("00500", 500, 0)),
            drawStatus = DrawStatus.OFFICIAL,
            lastCheckEpochMillis = millis(iso),
            lastCheckFailed = true,
        )

    private val after2026 = checkedAt("2026-12-22T13:00:00Z")

    @Test
    fun aNewDrawKeepsOnlyTheNumbersAndTheirAmounts() {
        assertEquals(
            AppState(listOf(Ticket("90000", 2_000), Ticket("00500", 500))),
            after2026.forDrawAt(millis("2027-12-22T08:00:00Z")),
        )
    }

    @Test
    fun theStateLastsUntilTheEndOfJune() {
        listOf("2026-12-22T13:00:01Z", "2026-12-31T23:59:59Z", "2027-01-01T00:00:00Z", "2027-06-30T23:59:59Z")
            .forEach { assertSame(after2026, after2026.forDrawAt(millis(it)), it) }
        assertEquals(DrawStatus.UNKNOWN, after2026.forDrawAt(millis("2027-07-01T00:00:00Z")).drawStatus)
    }

    @Test
    fun aCheckInSpringStillBelongsToTheDrawOfDecember() {
        val spring = checkedAt("2027-03-01T10:00:00Z")
        assertSame(spring, spring.forDrawAt(millis("2027-06-30T23:59:59Z")))
        assertEquals(null, spring.forDrawAt(millis("2027-07-01T00:00:00Z")).lastCheckEpochMillis)
    }

    @Test
    fun nothingIsForgottenWithoutAPreviousCheck() {
        val unchecked = AppState(listOf(Ticket("90000", 2_000)), lastCheckFailed = true)
        assertSame(unchecked, unchecked.forDrawAt(millis("2027-12-22T08:00:00Z")))
    }

    @Test
    fun theOfficialListOfTheYearBeforeDoesNotStopTheWatch() {
        assertTrue(after2026.isWatchDue(millis("2027-12-22T08:00:00Z")))
        assertFalse(checkedAt("2027-12-22T12:00:00Z").isWatchDue(millis("2027-12-22T12:05:00Z")))
    }

    @Test
    fun theWatchNeedsNumbersAndTheAutomaticWindow() {
        assertFalse(AppState().isWatchDue(millis("2027-12-22T08:00:00Z")))
        assertFalse(after2026.isWatchDue(millis("2027-12-22T07:59:59Z")))
        assertTrue(after2026.isWatchDue(millis("2027-12-22T13:29:59Z")))
        assertFalse(after2026.isWatchDue(millis("2027-12-22T13:30:00Z")))
    }
}
