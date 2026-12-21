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
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.core.util.Money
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
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class TicketsViewModel(
    repository: TicketRepository,
    private val addTicket: AddTicketUseCase,
    private val editTicket: EditTicketUseCase,
    private val deleteTicket: DeleteTicketUseCase,
    private val checkTickets: CheckTicketsUseCase,
    private val addSources: AddSourceStore,
    private val sorts: TicketSortStore,
    private val clock: Clock = Clock.System,
    private val checkInterval: Duration = DrawCalendar.CHECK_INTERVAL,
) : ViewModel() {
    private val local = MutableStateFlow(TicketsUiState(addSource = addSources.remembered, sort = sorts.selected))

    // Refreshes "comprobado hace N min" without a new check.
    private val tick = MutableStateFlow(0L)
    private var polling: Job? = null

    val state: StateFlow<TicketsUiState> =
        combine(repository.state, local, tick) { app, ui, _ ->
            TicketsUiMapper.map(app, clock.now().toEpochMilliseconds(), ui.sort).copy(
                checking = ui.checking,
                form = ui.form,
                addSource = ui.addSource,
                sort = ui.sort,
                pendingDelete = ui.pendingDelete,
                scanning = ui.scanning,
                scanReview = ui.scanReview,
                message = ui.message,
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, local.value)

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

    fun onAddClick() {
        local.value = local.value.copy(form = TicketForm())
    }

    fun onEditClick(number: String) {
        val item = state.value.items.firstOrNull { it.number == number } ?: return
        val cents = Money.parse(item.played) ?: return
        local.value =
            local.value.copy(form = TicketForm(number, number, TicketsUiMapper.amountForForm(cents)))
    }

    fun onFormChange(
        number: String,
        amount: String,
    ) {
        val form = local.value.form ?: return
        local.value =
            local.value.copy(
                form = form.copy(number = number.filter(Char::isDigit).take(5), amount = amount, error = null),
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
                    form.originalNumber == null -> addTicket(form.number, cents)
                    else -> editTicket(form.originalNumber, form.number, cents)
                }
            local.value =
                if (error == null) {
                    local.value.copy(form = null)
                } else {
                    local.value.copy(form = form.copy(error = TicketsUiMapper.error(error)))
                }
            // A new number is checked straight away instead of waiting for the next round.
            if (error == null) check(manual = true)
        }
    }

    private var scans = 0

    fun onScanEvent(event: ScanEvent) {
        local.value =
            when (event) {
                ScanEvent.Reading -> local.value.copy(scanning = true)
                ScanEvent.Cancelled -> local.value.copy(scanning = false)
                ScanEvent.Failed -> local.value.copy(scanning = false, message = ScanReviewMapper.READ_FAILED)
                is ScanEvent.Text ->
                    local.value.copy(
                        scanning = false,
                        scanReview = ScanReviewMapper.map(++scans, TicketTextParser.parse(event.lines)),
                    )
            }
    }

    fun onMessageShown() {
        local.value = local.value.copy(message = null)
    }

    fun onScanDismiss() {
        local.value = local.value.copy(scanReview = null)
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
            rows.forEach { row -> addTicket(row.number, Money.parse(row.amount) ?: return@forEach) }
            local.value = local.value.copy(scanReview = null)
            check(manual = true)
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
            deleteTicket(number)
            local.value = local.value.copy(pendingDelete = null)
        }
    }
}
