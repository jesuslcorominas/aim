package com.jesuslcorominas.aim.ui

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.repository.LotteryRepository
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.usecase.AddTicketUseCase
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DeleteTicketUseCase
import com.jesuslcorominas.aim.core.usecase.EditTicketUseCase
import com.jesuslcorominas.aim.core.usecase.SetTicketPhotoUseCase
import com.jesuslcorominas.aim.ui.scan.ScanEvent
import com.jesuslcorominas.aim.ui.scan.ScanRow
import com.jesuslcorominas.aim.ui.tickets.AddSource
import com.jesuslcorominas.aim.ui.tickets.AddSourceStore
import com.jesuslcorominas.aim.ui.tickets.TicketForm
import com.jesuslcorominas.aim.ui.tickets.TicketPhotoStore
import com.jesuslcorominas.aim.ui.tickets.TicketSort
import com.jesuslcorominas.aim.ui.tickets.TicketSortStore
import com.jesuslcorominas.aim.ui.tickets.TicketsUiMapper
import com.jesuslcorominas.aim.ui.tickets.TicketsViewModel
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class TicketsViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()

    private class Repo(
        initial: AppState = AppState(),
    ) : TicketRepository {
        override val state = MutableStateFlow(initial)

        override suspend fun current() = state.value

        override suspend fun update(transform: (AppState) -> AppState): AppState {
            state.value = transform(state.value)
            return state.value
        }
    }

    private class Lottery : LotteryRepository {
        var calls = 0
        var prizes = mapOf<String, Long>()

        override suspend fun results(
            numbers: Set<String>,
            drawYear: Int,
        ): DrawResults {
            calls++
            return DrawResults(DrawStatus.IN_PROGRESS, prizes)
        }

        override suspend fun mainPrizes(drawYear: Int): MainPrizes? = null
    }

    private val clock =
        object : Clock {
            override fun now() = Instant.parse("2026-12-22T10:00:00Z")
        }

    /** Photos in memory: [import] keeps a copy named after its source. */
    private class Photos : TicketPhotoStore {
        val files = mutableSetOf<String>()
        var unreadable = setOf<String>()

        override suspend fun import(source: String): String? =
            if (source in unreadable) null else "copy-of-$source".also { files += it }

        override fun exists(name: String) = name in files

        override suspend fun retainOnly(names: Set<String>) {
            files.retainAll(names)
        }
    }

    private lateinit var repo: Repo
    private lateinit var lottery: Lottery
    private lateinit var photos: Photos
    private val notified = mutableListOf<PrizeNotification>()

    @BeforeTest
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        initial: AppState = AppState(),
        clock: Clock = this.clock,
    ): TicketsViewModel {
        repo = Repo(initial)
        lottery = Lottery()
        photos = Photos().apply { files += initial.tickets.mapNotNull { it.photo } + "orphan.jpg" }
        val check = CheckTicketsUseCase(repo, lottery, { notified += it }, clock)
        return TicketsViewModel(
            repo,
            AddTicketUseCase(repo, clock),
            EditTicketUseCase(repo, clock),
            DeleteTicketUseCase(repo, clock),
            check,
            AddSourceStore(settings),
            TicketSortStore(settings),
            SetTicketPhotoUseCase(repo, clock),
            photos,
            clock,
        )
    }

    @Test
    fun showsTheStoredTickets() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000, 125_000))))
            runCurrent()
            val item =
                vm.state.value.items
                    .single()
            assertEquals("07834", item.number)
            assertEquals("¡Premio! 1.250 €", item.prize)
            assertEquals("20 €", vm.state.value.totalPlayed)
            assertEquals("1.250 €", vm.state.value.totalWon)
        }

    @Test
    fun addsATicketAndChecksIt() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onAddClick()
            vm.onFormChange("07a834", "5")
            runCurrent()
            assertEquals(TicketForm(number = "07834", amount = "5"), vm.state.value.form)
            lottery.prizes = mapOf("07834" to 2_000L)
            vm.onFormSave()
            advanceUntilIdle()
            assertNull(vm.state.value.form)
            assertEquals(listOf(Ticket("07834", 500, 2_000, 500)), repo.state.value.tickets)
            assertEquals(1, notified.size)
        }

    @Test
    fun invalidFormShowsTheError() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onAddClick()
            vm.onFormChange("123", "20")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(
                "El número debe tener 5 cifras",
                vm.state.value.form
                    ?.error,
            )
            vm.onFormChange("12345", "abc")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(
                "Introduce una cantidad entre 0,01 y 20.000 €",
                vm.state.value.form
                    ?.error,
            )
            vm.onFormDismiss()
            runCurrent()
            assertNull(vm.state.value.form)
        }

    @Test
    fun editsAndDeletes() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 250))))
            runCurrent()
            vm.onEditClick("07834")
            runCurrent()
            assertEquals(TicketForm("07834", "07834", "2,50"), vm.state.value.form)
            vm.onFormChange("07834", "10")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(
                1_000,
                repo.state.value.tickets
                    .single()
                    .amountCents,
            )

            vm.onDeleteClick("07834")
            runCurrent()
            assertEquals("07834", vm.state.value.pendingDelete)
            vm.onDeleteDismiss()
            vm.onDeleteClick("07834")
            vm.onDeleteConfirm()
            advanceUntilIdle()
            assertEquals(emptyList(), repo.state.value.tickets)
            assertNull(vm.state.value.pendingDelete)
        }

    @Test
    fun pollsEveryFiveMinutesWhileResumed() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000))))
            vm.onResume()
            vm.onResume() // a second resume does not start another loop
            runCurrent()
            assertEquals(1, lottery.calls)
            advanceTimeBy(5.minutes)
            runCurrent()
            assertEquals(2, lottery.calls)
            vm.onPause()
            advanceTimeBy(30.minutes)
            assertEquals(2, lottery.calls)
            vm.checkNow()
            advanceUntilIdle()
            assertEquals(3, lottery.calls)
            vm.onPause()
        }

    @Test
    fun scannedParticipationIsReviewedThenSaved() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("12345", 2_000))))
            vm.onScanEvent(ScanEvent.Reading)
            runCurrent()
            assertTrue(vm.state.value.scanning)

            vm.onScanEvent(
                ScanEvent.Text(
                    listOf("PARTICIPACIÓN", "NÚMEROS 12345 - 67890", "JUEGA 2 € EN CADA NÚMERO", "DONATIVO 0,50 €"),
                ),
            )
            runCurrent()
            val review = assertNotNull(vm.state.value.scanReview)
            assertEquals(false, vm.state.value.scanning)
            assertEquals("Revisa el boleto · Participación", review.title)
            assertEquals(listOf(ScanRow("12345", "2"), ScanRow("67890", "2")), review.rows)
            assertTrue(review.notes.any { "Donativo de 0,50 €" in it })

            vm.onScanConfirm(review.rows)
            advanceUntilIdle()
            assertNull(vm.state.value.scanReview)
            // 12345 was already there: the amounts add up.
            assertEquals(
                listOf("12345" to 2_200L, "67890" to 200L),
                repo.state.value.tickets
                    .map { it.number to it.amountCents },
            )
        }

    @Test
    fun aWrongRowKeepsTheReviewOpenAndSavesNothing() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onScanEvent(ScanEvent.Text(listOf("nada legible")))
            runCurrent()
            val review = assertNotNull(vm.state.value.scanReview)
            assertEquals(listOf(ScanRow("", "")), review.rows)

            vm.onScanConfirm(listOf(ScanRow("07834", "20"), ScanRow("123", "20"), ScanRow("11111", "")))
            advanceUntilIdle()
            val errors = assertNotNull(vm.state.value.scanReview).errors
            assertEquals(setOf(1, 2), errors.keys)
            assertTrue(
                repo.state.value.tickets
                    .isEmpty(),
            )
        }

    @Test
    fun aPhotoThatCannotBeReadShowsAMessage() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onScanEvent(ScanEvent.Reading)
            vm.onScanEvent(ScanEvent.Failed)
            runCurrent()
            assertEquals(false, vm.state.value.scanning)
            assertNotNull(vm.state.value.message)
            vm.onMessageShown()
            runCurrent()
            assertNull(vm.state.value.message)
        }

    @Test
    fun aKeptWayOfAddingIsRememberedUntilTheUserAsksAgain() =
        runTest(dispatcher) {
            val first = viewModel()
            assertEquals(null, first.state.value.addSource)

            first.onAddSourceChosen(AddSource.PHOTO, remember = true)
            runCurrent()
            assertEquals(AddSource.PHOTO, first.state.value.addSource)
            // Kept on the device: a new screen starts with it.
            assertEquals(AddSource.PHOTO, viewModel().state.value.addSource)

            val second = viewModel()
            second.onAddSourceForgotten()
            runCurrent()
            assertEquals(null, second.state.value.addSource)
            second.onAddSourceChosen(AddSource.MANUAL, remember = false)
            runCurrent()
            assertEquals(null, second.state.value.addSource)
            assertEquals(null, viewModel().state.value.addSource)
        }

    private val sortable =
        AppState(listOf(Ticket("30000", 2_000), Ticket("10000", 4_000, 0), Ticket("20000", 2_000, 125_000)))

    @Test
    fun withoutAChoiceTheListIsOrderedByPrize() =
        runTest(dispatcher) {
            val vm = viewModel(sortable)
            runCurrent()
            assertEquals(TicketSort.PRIZE, vm.state.value.sort)
            assertEquals(
                listOf("20000", "10000", "30000"),
                vm.state.value.items
                    .map { it.number },
            )
        }

    @Test
    fun theChosenOrderIsKeptOnTheDevice() =
        runTest(dispatcher) {
            val first = viewModel(sortable)
            first.onSortChange(TicketSort.NUMBER)
            runCurrent()
            assertEquals(TicketSort.NUMBER, first.state.value.sort)
            assertEquals(
                listOf("10000", "20000", "30000"),
                first.state.value.items
                    .map { it.number },
            )

            // A new screen starts with it.
            val second = viewModel(sortable)
            runCurrent()
            assertEquals(TicketSort.NUMBER, second.state.value.sort)
            assertEquals(
                listOf("10000", "20000", "30000"),
                second.state.value.items
                    .map { it.number },
            )
        }

    @Test
    fun anUnknownSavedOrderFallsBackToPrize() =
        runTest(dispatcher) {
            settings.putString("ticket_sort", "BASURA")
            val vm = viewModel(sortable)
            runCurrent()
            assertEquals(TicketSort.PRIZE, vm.state.value.sort)
            assertEquals(
                listOf("20000", "10000", "30000"),
                vm.state.value.items
                    .map { it.number },
            )
        }

    @Test
    fun afterHalfPastTwoOnlyWhatTheUserDoesIsChecked() =
        runTest(dispatcher) {
            val afterWindow =
                object : Clock {
                    override fun now() = Instant.parse("2026-12-22T13:30:00Z")
                }
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000))), afterWindow)
            vm.onResume()
            runCurrent()
            advanceTimeBy(5.minutes)
            runCurrent()
            assertEquals(0, lottery.calls)
            vm.onPause()

            vm.checkNow()
            advanceUntilIdle()
            assertEquals(1, lottery.calls)

            vm.onAddClick()
            vm.onFormChange("11111", "20")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(2, lottery.calls)

            vm.onScanEvent(ScanEvent.Text(listOf("nada legible")))
            runCurrent()
            vm.onScanConfirm(listOf(ScanRow("22222", "20")))
            advanceUntilIdle()
            assertEquals(3, lottery.calls)
        }

    @Test
    fun onlyOneTicketIsTurnedAndDeletingItTurnsNone() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000), Ticket("11111", 2_000))))
            vm.onFlip("07834")
            runCurrent()
            assertEquals("07834", vm.state.value.flippedNumber)
            vm.onFlip("11111")
            runCurrent()
            assertEquals("11111", vm.state.value.flippedNumber)
            vm.onFlip("11111")
            runCurrent()
            assertNull(vm.state.value.flippedNumber)

            vm.onFlip("07834")
            vm.onDeleteClick("07834")
            vm.onDeleteConfirm()
            advanceUntilIdle()
            assertNull(vm.state.value.flippedNumber)
        }

    @Test
    fun notesAreAddedAndEditedInTheFormAndOpenedFromTheBack() =
        runTest(dispatcher) {
            val vm = viewModel()
            vm.onAddClick()
            vm.onFormChange("07834", "20", "A medias con Ana")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(
                "A medias con Ana",
                repo.state.value.tickets
                    .single()
                    .notes,
            )

            vm.onNotesClick("07834")
            runCurrent()
            assertEquals(TicketForm("07834", "07834", "20", notes = "A medias con Ana"), vm.state.value.form)
            vm.onFormChange("07834", "20", "x".repeat(600))
            runCurrent()
            assertEquals(
                500,
                vm.state.value.form
                    ?.notes
                    ?.length,
            )
            vm.onFormChange("07834", "20", "Bar de Pepe")
            vm.onFormSave()
            advanceUntilIdle()
            assertEquals(
                "Bar de Pepe",
                repo.state.value.tickets
                    .single()
                    .notes,
            )
            assertEquals(
                "Bar de Pepe",
                vm.state.value.items
                    .single()
                    .notes,
            )
        }

    @Test
    fun aScannedPhotoIsSharedByItsNumbersAndDiscardingTheReviewDeletesIt() =
        runTest(dispatcher) {
            val vm = viewModel()
            advanceUntilIdle()
            assertEquals(emptySet(), photos.files)

            vm.onScanEvent(ScanEvent.Text(listOf("NÚMEROS 12345 - 67890", "JUEGA 2 € EN CADA NÚMERO"), "uri-1"))
            advanceUntilIdle()
            val review = assertNotNull(vm.state.value.scanReview)
            assertEquals("copy-of-uri-1", review.photo)
            vm.onScanConfirm(review.rows)
            advanceUntilIdle()
            assertEquals(
                listOf("copy-of-uri-1", "copy-of-uri-1"),
                repo.state.value.tickets
                    .map { it.photo },
            )
            assertEquals(setOf("copy-of-uri-1"), photos.files)

            vm.onScanEvent(ScanEvent.Text(listOf("nada legible"), "uri-2"))
            advanceUntilIdle()
            assertEquals(setOf("copy-of-uri-1", "copy-of-uri-2"), photos.files)
            vm.onScanDismiss()
            advanceUntilIdle()
            assertEquals(setOf("copy-of-uri-1"), photos.files)
        }

    @Test
    fun aSharedPhotoLastsUntilItsLastNumberIsDeleted() =
        runTest(dispatcher) {
            val vm =
                viewModel(
                    AppState(listOf(Ticket("12345", 200, photo = "a.jpg"), Ticket("67890", 200, photo = "a.jpg"))),
                )
            advanceUntilIdle()
            // Cleaning up on start: nothing used the orphan.
            assertEquals(setOf("a.jpg"), photos.files)
            vm.onDeleteClick("12345")
            vm.onDeleteConfirm()
            advanceUntilIdle()
            assertEquals(setOf("a.jpg"), photos.files)
            vm.onDeleteClick("67890")
            vm.onDeleteConfirm()
            advanceUntilIdle()
            assertEquals(emptySet(), photos.files)
        }

    @Test
    fun aPhotoIsTakenForANumberAndReplacesTheOldOne() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000, photo = "old.jpg"), Ticket("11111", 2_000))))
            // The number for the photo was lost (the app died while the camera was open): it says so.
            vm.onPhotoPicked(null, "lost")
            advanceUntilIdle()
            assertNull(
                repo.state.value.tickets[1]
                    .photo,
            )
            assertEquals(TicketsUiMapper.PHOTO_NOT_SAVED, vm.state.value.message)
            assertEquals(setOf("old.jpg"), photos.files)
            vm.onMessageShown()

            vm.onPhotoPicked("07834", "uri-3")
            advanceUntilIdle()
            assertEquals(
                "copy-of-uri-3",
                repo.state.value.tickets[0]
                    .photo,
            )
            assertEquals(setOf("copy-of-uri-3"), photos.files)

            photos.unreadable = setOf("bad")
            vm.onPhotoPicked("11111", "bad")
            advanceUntilIdle()
            assertNull(
                repo.state.value.tickets[1]
                    .photo,
            )
            assertEquals(TicketsUiMapper.PHOTO_NOT_SAVED, vm.state.value.message)
        }

    @Test
    fun removingAPhotoAsksFirst() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000, photo = "a.jpg"))))
            vm.onRemovePhotoClick("07834")
            runCurrent()
            assertEquals("07834", vm.state.value.pendingPhotoRemoval)
            vm.onRemovePhotoDismiss()
            advanceUntilIdle()
            assertEquals(
                "a.jpg",
                repo.state.value.tickets
                    .single()
                    .photo,
            )

            vm.onRemovePhotoClick("07834")
            vm.onRemovePhotoConfirm()
            advanceUntilIdle()
            assertNull(
                repo.state.value.tickets
                    .single()
                    .photo,
            )
            assertNull(vm.state.value.pendingPhotoRemoval)
            assertEquals(emptySet(), photos.files)
        }

    @Test
    fun aPhotoThatIsNotThereShowsAsNone() =
        runTest(dispatcher) {
            val vm = viewModel(AppState(listOf(Ticket("07834", 2_000, photo = "a.jpg"))))
            photos.files.clear()
            vm.onPhotoClick("whatever")
            runCurrent()
            assertNull(
                vm.state.value.items
                    .single()
                    .photo,
            )
            assertEquals("whatever", vm.state.value.viewingPhoto)
            vm.onPhotoViewerClose()
            runCurrent()
            assertNull(vm.state.value.viewingPhoto)
        }
}
