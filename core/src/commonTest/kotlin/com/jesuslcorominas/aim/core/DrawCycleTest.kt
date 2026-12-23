package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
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

    // Without drawYear nor history: what version 1.0.2 leaves stored.
    private fun checkedAt(iso: String) =
        AppState(
            tickets = listOf(Ticket("90000", 2_000, 2_000, 2_000), Ticket("00500", 500, 0)),
            drawStatus = DrawStatus.OFFICIAL,
            lastCheckEpochMillis = millis(iso),
            lastCheckFailed = true,
        )

    private val after2026 = checkedAt("2026-12-22T13:00:00Z")
    private val archived2026 =
        PastDraw(2026, listOf(Ticket("90000", 2_000, 2_000), Ticket("00500", 500, 0)), DrawStatus.OFFICIAL)
    private val clean2027 =
        AppState(
            tickets = listOf(Ticket("90000", 2_000), Ticket("00500", 500)),
            drawYear = 2027,
            history = listOf(archived2026),
        )

    @Test
    fun aNewDrawArchivesTheOldOneAndKeepsTheNumbersAndTheirAmounts() {
        assertEquals(clean2027, after2026.forDrawAt(millis("2027-12-22T08:00:00Z")))
    }

    @Test
    fun aNewDrawKeepsTheNotesForgetsThePhotosAndArchivesNeither() {
        val withPhotoAndNotes =
            after2026.copy(
                tickets =
                    listOf(
                        Ticket("90000", 2_000, 2_000, 2_000, photo = "a.jpg", notes = "A medias con Ana"),
                        Ticket("00500", 500, 0, photo = "a.jpg"),
                    ),
            )
        val in2027 = withPhotoAndNotes.forDrawAt(millis("2027-12-22T08:00:00Z"))
        assertEquals(listOf(Ticket("90000", 2_000, notes = "A medias con Ana"), Ticket("00500", 500)), in2027.tickets)
        assertEquals(listOf(archived2026), in2027.history)
    }

    @Test
    fun theMainPrizesOfTheOldDrawAreDroppedAndNotArchived() {
        val withMainPrizes = after2026.copy(drawYear = 2026, mainPrizes = MainPrizes(2026, List(13) { "00001" }))
        assertEquals(clean2027, withMainPrizes.forDrawAt(millis("2027-12-22T08:00:00Z")))
    }

    @Test
    fun theStateLastsUntilThe23rdOfMarch() {
        listOf("2026-12-22T13:00:01Z", "2026-12-31T23:59:59Z", "2027-01-01T00:00:00Z", "2027-03-23T22:59:59Z")
            .forEach { assertSame(after2026, after2026.forDrawAt(millis(it)), it) }
        assertEquals(clean2027, after2026.forDrawAt(millis("2027-03-23T23:00:00Z")))
    }

    @Test
    fun aCheckOfVersion102AfterThe24thOfMarchIsStillAboutTheDrawOfDecember() {
        // Version 1.0.2 lets the user check the draw of December until the end of June.
        listOf("2027-03-01T10:00:00Z", "2027-05-10T10:00:00Z", "2027-06-30T23:59:59Z").forEach {
            assertEquals(clean2027, checkedAt(it).forDrawAt(millis("2027-07-01T00:00:00Z")), it)
        }
    }

    @Test
    fun aStateOfUnknownDrawBelongsToTheCurrentOneAndIsArchivedWithTheNext() {
        val unchecked = AppState(listOf(Ticket("90000", 2_000)), lastCheckFailed = true)
        val in2026 = unchecked.forDrawAt(millis("2026-12-22T20:00:00Z"))
        assertEquals(unchecked.copy(drawYear = 2026), in2026)
        assertEquals(
            listOf(PastDraw(2026, listOf(Ticket("90000", 2_000)))),
            in2026.forDrawAt(millis("2027-03-24T00:00:00Z")).history,
        )
    }

    @Test
    fun everyYearIsArchivedAndTheOldOnesStay() {
        val after2027 =
            clean2027.copy(
                tickets = listOf(Ticket("90000", 4_000, 0), Ticket("11111", 2_000, 125_000, 125_000)),
                drawStatus = DrawStatus.PROVISIONAL,
                lastCheckEpochMillis = millis("2027-12-22T13:00:00Z"),
            )
        val archived2027 =
            PastDraw(2027, listOf(Ticket("90000", 4_000, 0), Ticket("11111", 2_000, 125_000)), DrawStatus.PROVISIONAL)

        val in2028 = after2027.forDrawAt(millis("2028-04-01T00:00:00Z"))
        assertEquals(listOf(archived2026, archived2027), in2028.history)
        assertSame(in2028, in2028.forDrawAt(millis("2028-04-01T00:00:00Z")))
        // Two years without opening the app: only the draw that was played is archived.
        assertEquals(listOf(archived2026, archived2027), after2027.forDrawAt(millis("2030-04-01T00:00:00Z")).history)
    }

    @Test
    fun withoutNumbersThereIsNothingToArchive() {
        val empty = AppState(drawYear = 2026, history = listOf(PastDraw(2025, archived2026.tickets)))
        assertEquals(empty.copy(drawYear = 2027), empty.forDrawAt(millis("2027-04-01T00:00:00Z")))
    }

    @Test
    fun aClockSetBackArchivesAndForgetsNothing() {
        assertSame(clean2027, clean2027.forDrawAt(millis("2027-01-10T10:00:00Z")))
        assertSame(clean2027, clean2027.forDrawAt(0))
    }

    @Test
    fun archivingTheSameYearAgainUpdatesItWithoutLosingPrizes() {
        // Archived too early, with the clock ahead; back in the right date the list changed and was checked in part.
        val again =
            clean2027.copy(
                tickets = listOf(Ticket("90000", 4_000), Ticket("11111", 2_000, 125_000)),
                drawStatus = DrawStatus.PROVISIONAL,
                drawYear = 2026,
            )
        assertEquals(
            listOf(
                PastDraw(
                    2026,
                    listOf(Ticket("90000", 4_000, 2_000), Ticket("11111", 2_000, 125_000), Ticket("00500", 500, 0)),
                    DrawStatus.OFFICIAL,
                ),
            ),
            again.forDrawAt(millis("2027-03-24T00:00:00Z")).history,
        )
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
