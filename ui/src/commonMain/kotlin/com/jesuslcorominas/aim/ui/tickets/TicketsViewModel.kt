package com.jesuslcorominas.aim.ui.tickets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.scan.TicketTextParser
import com.jesuslcorominas.aim.core.usecase.AddTicketUseCase
import com.jesuslcorominas.aim.core.usecase.CheckTicketsUseCase
import com.jesuslcorominas.aim.core.usecase.DeleteTicketUseCase
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import com.jesuslcorominas.aim.core.usecase.EditTicketUseCase
import com.jesuslcorominas.aim.core.usecase.SetTicketPhotoUseCase
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.core.util.TicketNotes
import com.jesuslcorominas.aim.core.util.TicketNumber
import com.jesuslcorominas.aim.ui.scan.ScanEvent
import com.jesuslcorominas.aim.ui.scan.ScanReviewMapper
import com.jesuslcorominas.aim.ui.scan.ScanRow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class TicketsViewModel(
    private val repository: TicketRepository,
    private val addTicket: AddTicketUseCase,
    private val editTicket: EditTicketUseCase,
    private val deleteTicket: DeleteTicketUseCase,
    private val checkTickets: CheckTicketsUseCase,
    private val addSources: AddSourceStore,
    private val sorts: TicketSortStore,
    private val setTicketPhoto: SetTicketPhotoUseCase,
    private val photos: TicketPhotoStore,
    private val clock: Clock = Clock.System,
    private val checkInterval: Duration = DrawCalendar.CHECK_INTERVAL,
) : ViewModel() {
    private val local = MutableStateFlow(TicketsUiState(addSource = addSources.remembered, sort = sorts.selected))

    // Refreshes "comprobado hace N min" without a new check.
    private val tick = MutableStateFlow(0L)
    private var polling: Job? = null

    // Keeping a photo, saving who uses it and deleting the unused ones go one at a time, so a copy is
    // never deleted before the ticket that uses it is saved.
    private val photoLock = Mutex()

    val state: StateFlow<TicketsUiState> =
        combine(repository.state, local, tick) { app, ui, _ ->
            TicketsUiMapper.map(app, clock.now().toEpochMilliseconds(), ui.sort, photos::exists).copy(
                checking = ui.checking,
                form = ui.form,
                addSource = ui.addSource,
                sort = ui.sort,
                pendingDelete = ui.pendingDelete,
                scanning = ui.scanning,
                scanReview = ui.scanReview,
                message = ui.message,
                flippedNumber = ui.flippedNumber,
                pendingPhotoRemoval = ui.pendingPhotoRemoval,
                viewingPhoto = ui.viewingPhoto,
                photoTarget = ui.photoTarget,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, local.value)

    init {
        // The background job may have started a new draw (it forgets the photos) since the last time.
        viewModelScope.launch { cleanUpPhotos() }
    }

    /** Checks now and then every [checkInterval] while the screen is visible. */
    fun onResume() {
        if (polling?.isActive == true) return
        polling =
            viewModelScope.launch {
                while (isActive) {
                    check(manual = false)
                    var waited = Duration.ZERO
                    while (waited < checkInterval) {
                        delay(1.minutes)
                        waited += 1.minutes
                        tick.value++
                    }
                }
            }
    }

    fun onPause() {
        polling?.cancel()
        polling = null
    }

    fun checkNow() {
        viewModelScope.launch { check(manual = true) }
    }

    // The screen's own polling is automatic and stops with the automatic window; what the user does is manual.
    private suspend fun check(manual: Boolean) {
        local.value = local.value.copy(checking = true)
        try {
            checkTickets(manual)
        } finally {
            local.value = local.value.copy(checking = false)
        }
    }

    /** The user picked how to add; with [remember] «AÑADIR» goes straight there from now on, without it, it asks again. */
    fun onAddSourceChosen(
        source: AddSource,
        remember: Boolean,
    ) {
        val kept = source.takeIf { remember }
        addSources.remembered = kept
        local.value = local.value.copy(addSource = kept)
    }

    /** Long press on «AÑADIR»: forget the kept way, so the choice is asked again. */
    fun onAddSourceForgotten() {
        addSources.remembered = null
        local.value = local.value.copy(addSource = null)
    }

    /** The user picked how to order the list; it is kept for the next time the app opens. */
    fun onSortChange(sort: TicketSort) {
        sorts.selected = sort
        local.value = local.value.copy(sort = sort)
    }

    /** A tap on a ticket turns it; on the turned one, back. Turning another one turns the previous back. */
    fun onFlip(number: String) {
        val flipped = local.value.flippedNumber
        local.value = local.value.copy(flippedNumber = if (flipped == number) null else number)
    }

    fun onAddClick() {
        local.value = local.value.copy(form = TicketForm())
    }

    fun onEditClick(number: String) {
        val item = state.value.items.firstOrNull { it.number == number } ?: return
        val cents = Money.parse(item.played) ?: return
        local.value =
            local.value.copy(
                form = TicketForm(number, number, TicketsUiMapper.amountForForm(cents), notes = item.notes),
            )
    }

    /** A tap on the notes on the back of a ticket edits them in the same sheet. */
    fun onNotesClick(number: String) = onEditClick(number)

    fun onFormChange(
        number: String,
        amount: String,
        notes: String =
            local.value.form
                ?.notes
                .orEmpty(),
    ) {
        val form = local.value.form ?: return
        local.value =
            local.value.copy(
                form =
                    form.copy(
                        number = number.filter(Char::isDigit).take(5),
                        amount = amount,
                        notes = notes.take(TicketNotes.MAX_LENGTH),
                        error = null,
                    ),
            )
    }

    fun onFormDismiss() {
        local.value = local.value.copy(form = null)
    }

    fun onFormSave() {
        val form = local.value.form ?: return
        viewModelScope.launch {
            val cents = Money.parse(form.amount)
            val error: TicketError? =
                when {
                    cents == null -> TicketError.INVALID_AMOUNT
                    form.originalNumber == null -> addTicket(form.number, cents, notes = form.notes)
                    else -> editTicket(form.originalNumber, form.number, cents, form.notes)
                }
            local.value =
                if (error == null) {
                    val flipped = local.value.flippedNumber
                    local.value.copy(
                        form = null,
                        // A turned ticket whose number changed stays turned.
                        flippedNumber = if (flipped == form.originalNumber) form.number else flipped,
                    )
                } else {
                    local.value.copy(form = form.copy(error = TicketsUiMapper.error(error)))
                }
            // A new number is checked straight away instead of waiting for the next round.
            if (error == null) check(manual = true)
        }
    }

    private var scans = 0

    fun onScanEvent(event: ScanEvent) {
        when (event) {
            ScanEvent.Reading -> local.value = local.value.copy(scanning = true)
            ScanEvent.Cancelled -> local.value = local.value.copy(scanning = false)
            ScanEvent.Failed -> local.value = local.value.copy(scanning = false, message = ScanReviewMapper.READ_FAILED)
            is ScanEvent.Text ->
                viewModelScope.launch {
                    // Kept now: the photo of the gallery may not be readable later. Discarded, cleaning up deletes it.
                    photoLock.withLock {
                        val photo = event.photo?.let { photos.import(it) }
                        local.value =
                            local.value.copy(
                                scanning = false,
                                scanReview =
                                    ScanReviewMapper
                                        .map(
                                            ++scans,
                                            TicketTextParser.parse(event.lines),
                                        ).copy(photo = photo),
                            )
                    }
                }
        }
    }

    fun onMessageShown() {
        local.value = local.value.copy(message = null)
    }

    fun onScanDismiss() {
        local.value = local.value.copy(scanReview = null)
        viewModelScope.launch { cleanUpPhotos() }
    }

    /** Saves every row, or none if any is wrong; a number already in the list adds the amount. */
    fun onScanConfirm(rows: List<ScanRow>) {
        val review = local.value.scanReview ?: return
        val errors =
            rows
                .mapIndexedNotNull { index, row ->
                    when {
                        !TicketNumber.isValid(row.number) -> index to TicketsUiMapper.error(TicketError.INVALID_NUMBER)
                        Money.parse(row.amount) == null -> index to TicketsUiMapper.error(TicketError.INVALID_AMOUNT)
                        else -> null
                    }
                }.toMap()
        if (errors.isNotEmpty() || rows.isEmpty()) {
            local.value = local.value.copy(scanReview = review.copy(rows = rows, errors = errors))
            return
        }
        viewModelScope.launch {
            rows.forEach { row -> addTicket(row.number, Money.parse(row.amount) ?: return@forEach, review.photo) }
            local.value = local.value.copy(scanReview = null)
            // A number already in the list with its own photo did not take this one.
            cleanUpPhotos()
            check(manual = true)
        }
    }

    /** Opens the photo of a ticket full screen. */
    fun onPhotoClick(photo: String) {
        local.value = local.value.copy(viewingPhoto = photo)
    }

    fun onPhotoViewerClose() {
        local.value = local.value.copy(viewingPhoto = null)
    }

    /** The camera or the gallery is about to choose a photo for [number]. */
    fun onPhotoTargetChosen(number: String) {
        local.value = local.value.copy(photoTarget = number)
    }

    /** The camera or the gallery gave [source] (a platform URI) for the number chosen before. */
    fun onPhotoPicked(source: String) {
        val number = local.value.photoTarget ?: return
        local.value = local.value.copy(photoTarget = null)
        viewModelScope.launch {
            val saved =
                photoLock.withLock {
                    val photo = photos.import(source) ?: return@withLock false
                    setTicketPhoto(number, photo) == null
                }
            if (!saved) local.value = local.value.copy(message = TicketsUiMapper.PHOTO_NOT_SAVED)
            // The previous photo of the number, or the new one if the number was gone meanwhile.
            cleanUpPhotos()
        }
    }

    fun onPhotoPickCancelled() {
        local.value = local.value.copy(photoTarget = null)
    }

    fun onRemovePhotoClick(number: String) {
        local.value = local.value.copy(pendingPhotoRemoval = number)
    }

    fun onRemovePhotoDismiss() {
        local.value = local.value.copy(pendingPhotoRemoval = null)
    }

    fun onRemovePhotoConfirm() {
        val number = local.value.pendingPhotoRemoval ?: return
        viewModelScope.launch {
            photoLock.withLock { setTicketPhoto(number, null) }
            local.value = local.value.copy(pendingPhotoRemoval = null)
            cleanUpPhotos()
        }
    }

    fun onDeleteClick(number: String) {
        local.value = local.value.copy(pendingDelete = number)
    }

    fun onDeleteDismiss() {
        local.value = local.value.copy(pendingDelete = null)
    }

    fun onDeleteConfirm() {
        val number = local.value.pendingDelete ?: return
        viewModelScope.launch {
            photoLock.withLock { deleteTicket(number) }
            local.value =
                local.value.copy(
                    pendingDelete = null,
                    flippedNumber = local.value.flippedNumber.takeIf { it != number },
                )
            cleanUpPhotos()
        }
    }

    /** Deletes the photos no number of the list (nor the open review of a scan) uses any more. */
    private suspend fun cleanUpPhotos() {
        photoLock.withLock {
            val tickets =
                repository
                    .current()
                    .forDrawAt(clock.now().toEpochMilliseconds())
                    .tickets
            photos.retainOnly(tickets.mapNotNull { it.photo }.toSet() + setOfNotNull(local.value.scanReview?.photo))
        }
    }
}
