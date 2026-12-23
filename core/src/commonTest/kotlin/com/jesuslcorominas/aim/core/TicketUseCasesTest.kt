package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.usecase.AddTicketUseCase
import com.jesuslcorominas.aim.core.usecase.DeleteTicketUseCase
import com.jesuslcorominas.aim.core.usecase.EditTicketUseCase
import com.jesuslcorominas.aim.core.usecase.SetTicketPhotoUseCase
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.core.usecase.TicketResult
import com.jesuslcorominas.aim.core.util.TicketNotes
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Instant

class TicketUseCasesTest {
    private fun clockAt(iso: String) =
        object : Clock {
            override fun now() = Instant.parse(iso)
        }

    private val clock = clockAt("2026-12-22T10:00:00Z")

    // The first change of the new cycle may come before its first check.
    private val after2026 = AppState(listOf(Ticket("07834", 2_000, 2_000, 2_000)), DrawStatus.OFFICIAL, drawYear = 2026)
    private val archived2026 = listOf(PastDraw(2026, listOf(Ticket("07834", 2_000, 2_000)), DrawStatus.OFFICIAL))
    private val spring = clockAt("2027-03-24T00:00:00Z")

    @Test
    fun changingTheListArchivesThePreviousDrawAsItWas() =
        runTest {
            suspend fun assertArchives(
                expected: List<Ticket>,
                change: suspend (TicketRepository) -> TicketResult,
            ) {
                val repo = FakeTicketRepository(after2026)
                assertNull(change(repo))
                assertEquals(AppState(expected, drawYear = 2027, history = archived2026), repo.current())
            }
            assertArchives(listOf(Ticket("07834", 2_500))) { AddTicketUseCase(it, spring)("07834", 500) }
            assertArchives(listOf(Ticket("11111", 500))) { EditTicketUseCase(it, spring)("07834", "11111", 500) }
            assertArchives(emptyList()) { DeleteTicketUseCase(it, spring)("07834") }
        }

    @Test
    fun addsANewNumber() =
        runTest {
            val repo = FakeTicketRepository()
            assertNull(AddTicketUseCase(repo, clock)("07834", 2_000))
            assertEquals(listOf(Ticket("07834", 2_000)), repo.current().tickets)
        }

    @Test
    fun addingAnExistingNumberAddsTheAmountAndKeepsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, prizePerDecimoCents = 0))))
            assertNull(AddTicketUseCase(repo, clock)("07834", 500))
            assertEquals(listOf(Ticket("07834", 2_500, prizePerDecimoCents = 0)), repo.current().tickets)
        }

    @Test
    fun addRejectsInvalidInput() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 1_999_000))))
            val add = AddTicketUseCase(repo, clock)
            assertEquals(TicketError.INVALID_NUMBER, add("7834", 2_000))
            assertEquals(TicketError.INVALID_AMOUNT, add("11111", 0))
            assertEquals(TicketError.INVALID_AMOUNT, add("07834", 2_000))
            assertEquals(listOf(Ticket("07834", 1_999_000)), repo.current().tickets)
        }

    @Test
    fun editingTheAmountKeepsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000))))
            assertNull(EditTicketUseCase(repo, clock)("07834", "07834", 1_000))
            assertEquals(Ticket("07834", 1_000, 100_000, 100_000), repo.current().tickets.single())
        }

    @Test
    fun editingTheNumberForgetsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000))))
            assertNull(EditTicketUseCase(repo, clock)("07834", "11111", 2_000))
            assertEquals(Ticket("11111", 2_000), repo.current().tickets.single())
        }

    @Test
    fun editRejectsDuplicatesMissingAndInvalid() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 2_000))))
            val edit = EditTicketUseCase(repo, clock)
            assertEquals(TicketError.DUPLICATED_NUMBER, edit("07834", "11111", 2_000))
            assertEquals(TicketError.NOT_FOUND, edit("22222", "33333", 2_000))
            assertEquals(TicketError.INVALID_NUMBER, edit("07834", "1", 2_000))
            assertEquals(TicketError.INVALID_AMOUNT, edit("07834", "07834", -1))
        }

    @Test
    fun addsANumberWithItsPhotoAndNotes() =
        runTest {
            val repo = FakeTicketRepository()
            assertNull(AddTicketUseCase(repo, clock)("07834", 2_000, photo = "a.jpg", notes = "  A medias con Ana \n"))
            assertEquals(
                listOf(Ticket("07834", 2_000, photo = "a.jpg", notes = "A medias con Ana")),
                repo.current().tickets,
            )
            assertNull(AddTicketUseCase(repo, clock)("11111", 2_000))
            assertEquals(Ticket("11111", 2_000, photo = null, notes = ""), repo.current().tickets.last())
        }

    @Test
    fun addingAnExistingNumberKeepsItsNotesAndTakesThePhotoOnlyIfItHadNone() =
        runTest {
            val repo =
                FakeTicketRepository(
                    AppState(
                        listOf(
                            Ticket("07834", 2_000, notes = "Lotería del bar"),
                            Ticket("11111", 2_000, photo = "old.jpg"),
                        ),
                    ),
                )
            val add = AddTicketUseCase(repo, clock)
            assertNull(add("07834", 2_000, photo = "new.jpg", notes = "Otra"))
            assertNull(add("11111", 2_000, photo = "new.jpg"))
            assertEquals(
                listOf(
                    Ticket("07834", 4_000, photo = "new.jpg", notes = "Lotería del bar"),
                    Ticket("11111", 4_000, photo = "old.jpg"),
                ),
                repo.current().tickets,
            )
        }

    @Test
    fun editingKeepsThePhotoAndChangesTheNotes() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000, "a.jpg", "Bar"))))
            val edit = EditTicketUseCase(repo, clock)
            assertNull(edit("07834", "07834", 1_000, notes = " Bar de Pepe "))
            assertEquals(
                Ticket("07834", 1_000, 100_000, 100_000, "a.jpg", "Bar de Pepe"),
                repo.current().tickets.single(),
            )
            assertNull(edit("07834", "07834", 1_000))
            assertEquals(
                "Bar de Pepe",
                repo
                    .current()
                    .tickets
                    .single()
                    .notes,
            )
        }

    @Test
    fun editingTheNumberKeepsThePhotoAndTheNotes() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000, "a.jpg", "Bar"))))
            assertNull(EditTicketUseCase(repo, clock)("07834", "11111", 2_000, notes = "Bar"))
            assertEquals(Ticket("11111", 2_000, photo = "a.jpg", notes = "Bar"), repo.current().tickets.single())
        }

    @Test
    fun notesUpTo500CharactersAreSavedAndLongerOnesAreRejected() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, notes = "Bar"))))
            val longest = "a".repeat(TicketNotes.MAX_LENGTH)
            assertEquals(
                TicketError.NOTES_TOO_LONG,
                AddTicketUseCase(repo, clock)("11111", 2_000, notes = longest + "b"),
            )
            assertEquals(
                TicketError.NOTES_TOO_LONG,
                EditTicketUseCase(repo, clock)(
                    "07834",
                    "07834",
                    2_000,
                    longest + "b",
                ),
            )
            assertEquals(listOf(Ticket("07834", 2_000, notes = "Bar")), repo.current().tickets)
            assertNull(AddTicketUseCase(repo, clock)("11111", 2_000, notes = " $longest "))
            assertEquals(
                longest,
                repo
                    .current()
                    .tickets
                    .last()
                    .notes,
            )
        }

    @Test
    fun clippingTheNotesNeverSplitsAnEmoji() {
        val max = TicketNotes.MAX_LENGTH
        assertEquals("Bar 🍀", TicketNotes.clip("Bar 🍀"))
        // The clover takes two chars: at the limit it does not fit whole, so it goes out whole.
        assertEquals("a".repeat(max - 1), TicketNotes.clip("a".repeat(max - 1) + "🍀"))
        assertEquals("a".repeat(max - 2) + "🍀", TicketNotes.clip("a".repeat(max - 2) + "🍀b"))
        assertEquals("a".repeat(max), TicketNotes.clip("a".repeat(max + 10)))
    }

    @Test
    fun setsAndRemovesThePhotoOfANumber() =
        runTest {
            val repo =
                FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, notes = "Bar"), Ticket("11111", 2_000))))
            val setPhoto = SetTicketPhotoUseCase(repo, clock)
            assertNull(setPhoto("07834", "a.jpg"))
            assertEquals(
                listOf(Ticket("07834", 2_000, photo = "a.jpg", notes = "Bar"), Ticket("11111", 2_000)),
                repo.current().tickets,
            )
            assertNull(setPhoto("07834", null))
            assertNull(
                repo
                    .current()
                    .tickets
                    .first()
                    .photo,
            )
            assertEquals(TicketError.NOT_FOUND, setPhoto("22222", "b.jpg"))
        }

    @Test
    fun deletesANumber() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 2_000))))
            val delete = DeleteTicketUseCase(repo, clock)
            assertNull(delete("07834"))
            assertEquals(TicketError.NOT_FOUND, delete("07834"))
            assertEquals(listOf(Ticket("11111", 2_000)), repo.current().tickets)
        }
}
