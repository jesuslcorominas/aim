package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant

class CheckTicketsUseCaseTest {
    private val now = Instant.parse("2026-12-22T10:00:00Z")
    private val clock =
        object : Clock {
            override fun now() = now
        }

    private fun useCase(
        repo: FakeTicketRepository,
        lottery: FakeLotteryRepository,
        notifier: RecordingNotifier,
    ) = CheckTicketsUseCase(repo, lottery, notifier, clock)

    @Test
    fun nothingToCheckWithoutTickets() =
        runTest {
            val lottery = FakeLotteryRepository()
            val outcome = useCase(FakeTicketRepository(), lottery, RecordingNotifier())()
            assertEquals(Outcome.NothingToCheck, outcome)
            assertTrue(lottery.requests.isEmpty())
        }

    @Test
    fun storesPrizesAndNotifiesOnlyTheWinners() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 500), Ticket("11111", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 100_000)))
            val notifier = RecordingNotifier()

            val outcome = useCase(repo, lottery, notifier)()

            val expected = listOf(PrizeNotification("07834", 500, 25_000))
            assertEquals(Outcome.Checked(expected), outcome)
            assertEquals(listOf(expected), notifier.notified)
            assertEquals(setOf("07834", "11111") to 2026, lottery.requests.single())
            val state = repo.current()
            assertEquals(DrawStatus.IN_PROGRESS, state.drawStatus)
            assertEquals(now.toEpochMilliseconds(), state.lastCheckEpochMillis)
            assertEquals(
                listOf(Ticket("07834", 500, 100_000, 25_000), Ticket("11111", 2_000, 0, null)),
                state.tickets,
            )
        }

    @Test
    fun samePrizeIsNotNotifiedTwiceButAChangeIs() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 2_000)))
            val notifier = RecordingNotifier()
            val check = useCase(repo, lottery, notifier)

            check()
            check()
            assertEquals(1, notifier.notified.size)

            lottery.results = DrawResults(DrawStatus.PROVISIONAL, mapOf("07834" to 102_000))
            check()
            assertEquals(2, notifier.notified.size)
            assertEquals(PrizeNotification("07834", 2_000, 102_000), notifier.notified.last().single())
        }

    @Test
    fun aWithdrawnPrizeIsNotifiedAgainWhenItComesBack() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 2_000)))
            val notifier = RecordingNotifier()
            val check = useCase(repo, lottery, notifier)

            check()
            lottery.results = DrawResults(DrawStatus.IN_PROGRESS, emptyMap())
            check()
            assertEquals(
                null,
                repo
                    .current()
                    .tickets
                    .single()
                    .notifiedPrizeCents,
            )
            lottery.results = DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 2_000))
            check()
            assertEquals(2, notifier.notified.size)
        }

    @Test
    fun editingTheAmountChangesThePrizeAndNotifiesIt() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, mapOf("07834" to 2_000)))
            val notifier = RecordingNotifier()
            val check = useCase(repo, lottery, notifier)

            check()
            repo.update { s -> s.copy(tickets = s.tickets.map { it.copy(amountCents = 4_000) }) }
            val outcome = check()

            val expected = listOf(PrizeNotification("07834", 4_000, 4_000))
            assertEquals(Outcome.Final(expected), outcome)
            assertEquals(expected, notifier.notified.last())
            assertEquals(1, lottery.requests.size)
        }

    @Test
    fun nothingIsRequestedBeforeTheDraw() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.NOT_STARTED, emptyMap()))
            val before = Instant.parse("2026-12-22T07:59:00Z")
            val clock =
                object : Clock {
                    override fun now() = before
                }

            val outcome = CheckTicketsUseCase(repo, lottery, RecordingNotifier(), clock)()

            assertEquals(Outcome.BeforeDraw(Instant.parse("2026-12-22T08:00:00Z").toEpochMilliseconds()), outcome)
            assertTrue(lottery.requests.isEmpty())
            assertEquals(AppState(listOf(Ticket("07834", 2_000))), repo.current())
        }

    @Test
    fun officialListWithEveryPrizeStopsTheRequests() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, emptyMap()))
            val check = useCase(repo, lottery, RecordingNotifier())

            check()
            val outcome = check()

            assertEquals(Outcome.Final(emptyList()), outcome)
            assertEquals(1, lottery.requests.size)
        }

    @Test
    fun aNewNumberAfterTheOfficialListIsStillChecked() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, emptyMap()))
            val check = useCase(repo, lottery, RecordingNotifier())

            check()
            repo.update { it.copy(tickets = it.tickets + Ticket("11111", 2_000)) }
            val outcome = check()

            assertIs<Outcome.Checked>(outcome)
            assertEquals(2, lottery.requests.size)
        }

    @Test
    fun failureKeepsPrizesAndFlagsTheState() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000, 2_000, 2_000))))
            val lottery = FakeLotteryRepository(error = IllegalStateException("blocked"))
            val notifier = RecordingNotifier()

            val outcome = useCase(repo, lottery, notifier)()

            assertIs<Outcome.Failed>(outcome)
            assertTrue(repo.current().lastCheckFailed)
            assertEquals(Ticket("07834", 2_000, 2_000, 2_000), repo.current().tickets.single())
            assertTrue(notifier.notified.isEmpty())
        }

    private fun clockAt(iso: String) =
        object : Clock {
            override fun now() = Instant.parse(iso)
        }

    @Test
    fun automaticCheckStillRunsAtTheLastSecondOfTheWindow() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.PROVISIONAL, emptyMap()))

            val outcome = CheckTicketsUseCase(repo, lottery, RecordingNotifier(), clockAt("2026-12-22T13:29:59Z"))()

            assertIs<Outcome.Checked>(outcome)
            assertEquals(1, lottery.requests.size)
        }

    @Test
    fun automaticCheckRequestsNothingFromHalfPastTwo() =
        runTest {
            val initial = AppState(listOf(Ticket("07834", 2_000)))
            val repo = FakeTicketRepository(initial)
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.PROVISIONAL, mapOf("07834" to 100_000)))
            val notifier = RecordingNotifier()

            val outcome = CheckTicketsUseCase(repo, lottery, notifier, clockAt("2026-12-22T13:30:00Z"))()

            assertEquals(Outcome.OutsideWindow, outcome)
            assertTrue(lottery.requests.isEmpty())
            assertTrue(notifier.notified.isEmpty())
            assertEquals(initial, repo.current())
        }

    @Test
    fun manualCheckStillRequestsAndNotifiesAfterTheWindow() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.PROVISIONAL, mapOf("07834" to 100_000)))
            val notifier = RecordingNotifier()

            val outcome =
                CheckTicketsUseCase(repo, lottery, notifier, clockAt("2026-12-22T13:30:00Z"))(manual = true)

            val expected = listOf(PrizeNotification("07834", 2_000, 100_000))
            assertEquals(Outcome.Checked(expected), outcome)
            assertEquals(listOf(expected), notifier.notified)
            assertEquals(1, lottery.requests.size)
        }
}
