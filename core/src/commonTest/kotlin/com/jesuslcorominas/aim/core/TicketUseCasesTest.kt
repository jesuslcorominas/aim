package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.AddTicketUseCase
import com.jesuslcorominas.aim.core.usecase.DeleteTicketUseCase
import com.jesuslcorominas.aim.core.usecase.EditTicketUseCase
import com.jesuslcorominas.aim.core.usecase.TicketError
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TicketUseCasesTest {
    @Test
    fun addsANewNumber() =
        runTest {
            val repo = FakeTicketRepository()
            assertNull(AddTicketUseCase(repo)("07834", 2_000))
            assertEquals(listOf(Ticket("07834", 2_000)), repo.current().tickets)
        }

    @Test
    fun addingAnExistingNumberAddsTheAmountAndKeepsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, prizePerDecimoCents = 0))))
            assertNull(AddTicketUseCase(repo)("07834", 500))
            assertEquals(listOf(Ticket("07834", 2_500, prizePerDecimoCents = 0)), repo.current().tickets)
        }

    @Test
    fun addRejectsInvalidInput() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 1_999_000))))
            val add = AddTicketUseCase(repo)
            assertEquals(TicketError.INVALID_NUMBER, add("7834", 2_000))
            assertEquals(TicketError.INVALID_AMOUNT, add("11111", 0))
            assertEquals(TicketError.INVALID_AMOUNT, add("07834", 2_000))
            assertEquals(listOf(Ticket("07834", 1_999_000)), repo.current().tickets)
        }

    @Test
    fun editingTheAmountKeepsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000))))
            assertNull(EditTicketUseCase(repo)("07834", "07834", 1_000))
            assertEquals(Ticket("07834", 1_000, 100_000, 100_000), repo.current().tickets.single())
        }

    @Test
    fun editingTheNumberForgetsThePrize() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 100_000, 100_000))))
            assertNull(EditTicketUseCase(repo)("07834", "11111", 2_000))
            assertEquals(Ticket("11111", 2_000), repo.current().tickets.single())
        }

    @Test
    fun editRejectsDuplicatesMissingAndInvalid() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 2_000))))
            val edit = EditTicketUseCase(repo)
            assertEquals(TicketError.DUPLICATED_NUMBER, edit("07834", "11111", 2_000))
            assertEquals(TicketError.NOT_FOUND, edit("22222", "33333", 2_000))
            assertEquals(TicketError.INVALID_NUMBER, edit("07834", "1", 2_000))
            assertEquals(TicketError.INVALID_AMOUNT, edit("07834", "07834", -1))
        }

    @Test
    fun deletesANumber() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 2_000))))
            val delete = DeleteTicketUseCase(repo)
            assertNull(delete("07834"))
            assertEquals(TicketError.NOT_FOUND, delete("07834"))
            assertEquals(listOf(Ticket("11111", 2_000)), repo.current().tickets)
        }
}
