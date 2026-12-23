package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase.Outcome
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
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
            assertEquals(AppState(listOf(Ticket("07834", 2_000)), drawYear = 2026), repo.current())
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

    // What the 2026 draw leaves stored: a refund already notified, a number without prize and the official list.
    private val after2026 =
        AppState(
            tickets = listOf(Ticket("07834", 2_000, 2_000, 2_000), Ticket("11111", 500, 0)),
            drawStatus = DrawStatus.OFFICIAL,
            lastCheckEpochMillis = Instant.parse("2026-12-22T13:00:00Z").toEpochMilliseconds(),
        )

    @Test
    fun samePrizeAsTheYearBeforeIsNotified() =
        runTest {
            val repo = FakeTicketRepository(after2026)
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 2_000)))
            val notifier = RecordingNotifier()

            CheckTicketsUseCase(repo, lottery, notifier, clockAt("2027-12-22T10:00:00Z"))()

            assertEquals(listOf(listOf(PrizeNotification("07834", 2_000, 2_000))), notifier.notified)
        }

    private val archived2026 =
        PastDraw(2026, listOf(Ticket("07834", 2_000, 2_000), Ticket("11111", 500, 0)), DrawStatus.OFFICIAL)
    private val clean =
        AppState(
            tickets = listOf(Ticket("07834", 2_000), Ticket("11111", 500)),
            drawYear = 2027,
            history = listOf(archived2026),
        )

    @Test
    fun theFirstCheckOfTheNewCycleStoresTheCleanStateOnce() =
        runTest {
            listOf(false, true).forEach { manual ->
                val repo = FakeTicketRepository(after2026)
                val lottery = FakeLotteryRepository()
                val check = CheckTicketsUseCase(repo, lottery, RecordingNotifier(), clockAt("2027-03-23T23:00:00Z"))

                assertIs<Outcome.BeforeDraw>(check(manual))
                assertEquals(clean, repo.current())
                check(manual)
                assertEquals(1, repo.updates)
                assertTrue(lottery.requests.isEmpty())
            }
        }

    @Test
    fun aNumberAddedWhileArchivingThePreviousDrawIsKept() =
        runTest {
            val repo = FakeTicketRepository(after2026)
            repo.writeInBetween = { it.copy(tickets = it.tickets + Ticket("22222", 1_000)) }

            CheckTicketsUseCase(repo, FakeLotteryRepository(), RecordingNotifier(), clockAt("2027-11-15T10:00:00Z"))()

            val added = Ticket("22222", 1_000)
            assertEquals(
                clean.copy(
                    tickets = clean.tickets + added,
                    history = listOf(archived2026.copy(tickets = archived2026.tickets + added)),
                ),
                repo.current(),
            )
        }

    @Test
    fun nothingIsWrittenWithinTheSameCycle() =
        runTest {
            val repo = FakeTicketRepository(after2026)
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, mapOf("07834" to 2_000)))
            val march = clockAt("2027-03-23T22:59:59Z")

            assertEquals(Outcome.OutsideWindow, CheckTicketsUseCase(repo, lottery, RecordingNotifier(), march)())
            assertEquals(0, repo.updates)
            val outcome = CheckTicketsUseCase(repo, lottery, RecordingNotifier(), march)(manual = true)

            assertEquals(Outcome.Final(emptyList()), outcome)
            assertEquals(after2026, repo.current())
        }

    @Test
    fun outsideTheWindowNothingIsWrittenEvenWithAnOldState() =
        runTest {
            val repo = FakeTicketRepository(after2026)
            val check =
                CheckTicketsUseCase(repo, FakeLotteryRepository(), RecordingNotifier(), clockAt("2027-12-22T13:30:00Z"))

            assertEquals(Outcome.OutsideWindow, check())
            assertEquals(0, repo.updates)
        }

    @Test
    fun aFailureInTheNewDrawDoesNotBringBackTheOldPrizes() =
        runTest {
            val repo = FakeTicketRepository(after2026)
            val lottery = FakeLotteryRepository(error = IllegalStateException("blocked"))

            val outcome =
                CheckTicketsUseCase(repo, lottery, RecordingNotifier(), clockAt("2027-12-22T08:00:00Z"))()

            assertIs<Outcome.Failed>(outcome)
            assertEquals(clean.copy(lastCheckFailed = true), repo.current())
        }

    @Test
    fun aSuccessfulCheckSaysWhichDrawItIsAboutAndKeepsTheHistory() =
        runTest {
            // The clock went ahead and back: the state says 2027, but the results are those of 2026.
            val repo = FakeTicketRepository(clean)
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.PROVISIONAL, mapOf("07834" to 2_000)))
            val now = clockAt("2027-01-10T10:00:00Z")

            CheckTicketsUseCase(repo, lottery, RecordingNotifier(), now)(manual = true)

            assertEquals(2026, lottery.requests.single().second)
            assertEquals(2026, repo.current().drawYear)
            assertEquals(listOf(archived2026), repo.current().history)
        }

    private val gordoOnly = MainPrizes(2026, listOf("11076") + List(12) { null })
    private val allDrawn =
        MainPrizes(2026, "11076 41078 65539 83256 63042 46081 80438 94529 91256 09445 54028 68127 42599".split(" "))

    private fun inProgress() = FakeLotteryRepository(DrawResults(DrawStatus.IN_PROGRESS, mapOf("07834" to 2_000)))

    @Test
    fun aCheckWithResultsStoresTheMainPrizes() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = inProgress().apply { mainPrizes = gordoOnly }

            useCase(repo, lottery, RecordingNotifier())()

            assertEquals(listOf(2026), lottery.mainPrizesRequests)
            assertEquals(gordoOnly, repo.current().mainPrizes)
        }

    @Test
    fun theMainPrizesAreNotAskedWhenTheCheckGetsNoResults() =
        runTest {
            val tickets = AppState(listOf(Ticket("07834", 2_000)))
            val notStarted = FakeLotteryRepository(DrawResults(DrawStatus.NOT_STARTED, emptyMap()))
            useCase(FakeTicketRepository(tickets), notStarted, RecordingNotifier())()
            val failed = FakeLotteryRepository(error = IllegalStateException("blocked"))
            useCase(FakeTicketRepository(tickets), failed, RecordingNotifier())()
            val empty = inProgress()
            useCase(FakeTicketRepository(), empty, RecordingNotifier())()
            val before = inProgress()
            CheckTicketsUseCase(
                FakeTicketRepository(tickets),
                before,
                RecordingNotifier(),
                clockAt("2026-12-22T07:59:00Z"),
            )()
            val after = inProgress()
            CheckTicketsUseCase(
                FakeTicketRepository(tickets),
                after,
                RecordingNotifier(),
                clockAt("2026-12-22T13:30:00Z"),
            )()

            for (lottery in listOf(notStarted, failed, empty, before, after)) {
                assertEquals(emptyList(), lottery.mainPrizesRequests)
            }
        }

    @Test
    fun aFailingSummaryLeavesTheCheckAsItWasAndKeepsWhatWasKnown() =
        runTest {
            val initial = AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 500)), mainPrizes = gordoOnly)
            val withSummary = FakeTicketRepository(initial)
            val good = inProgress().apply { mainPrizes = gordoOnly }
            val goodNotifier = RecordingNotifier()
            val goodOutcome = useCase(withSummary, good, goodNotifier)()

            for (broken in listOf<FakeLotteryRepository.() -> Unit>(
                { mainPrizesError = IllegalStateException("down") },
                { mainPrizes = null },
                { mainPrizes = MainPrizes(2025, allDrawn.numbers) },
            )) {
                val repo = FakeTicketRepository(initial)
                val notifier = RecordingNotifier()
                val outcome = useCase(repo, inProgress().apply(broken), notifier)()

                assertEquals(goodOutcome, outcome)
                assertEquals(goodNotifier.notified, notifier.notified)
                assertEquals(withSummary.current(), repo.current())
                assertEquals(false, repo.current().lastCheckFailed)
            }
        }

    @Test
    fun aKnownMainPrizeDoesNotGoBackToPending() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000)), mainPrizes = gordoOnly))
            val later = MainPrizes(2026, listOf<String?>(null, "41078") + List(11) { null })

            useCase(repo, inProgress().apply { mainPrizes = later }, RecordingNotifier())()

            assertEquals(listOf("11076", "41078") + List(11) { null }, repo.current().mainPrizes?.numbers)
        }

    @Test
    fun theOfficialListStillAsksForTheMainPrizesUntilTheyAreComplete() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, emptyMap()))
            val check = useCase(repo, lottery, RecordingNotifier())

            check()
            lottery.mainPrizes = gordoOnly
            assertIs<Outcome.Final>(check())
            assertEquals(gordoOnly, repo.current().mainPrizes)
            lottery.mainPrizes = allDrawn
            assertIs<Outcome.Final>(check())
            assertEquals(allDrawn, repo.current().mainPrizes)
            assertIs<Outcome.Final>(check())

            assertEquals(1, lottery.requests.size)
            assertEquals(3, lottery.mainPrizesRequests.size)
        }

    @Test
    fun withoutSummaryStoredTheOfficialListHasNoMainPrizes() =
        runTest {
            val repo = FakeTicketRepository(AppState(listOf(Ticket("07834", 2_000))))
            val lottery = FakeLotteryRepository(DrawResults(DrawStatus.OFFICIAL, emptyMap()))
            useCase(repo, lottery, RecordingNotifier())()
            assertNull(repo.current().mainPrizes)
        }
}
