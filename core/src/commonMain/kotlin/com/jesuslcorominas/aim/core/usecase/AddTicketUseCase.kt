package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.core.util.TicketNumber
import kotlin.time.Clock

/**
 * Adds a number. If it is already in the list, the amount is added to the existing one, since buying
 * another share of the same number is the usual reason to enter it twice. Like editing and deleting, it
 * archives first a previous draw still in the list, so that one stays as it was.
 */
class AddTicketUseCase(
    private val repository: TicketRepository,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(
        number: String,
        amountCents: Long,
    ): TicketResult {
        if (!TicketNumber.isValid(number)) return TicketError.INVALID_NUMBER
        if (amountCents !in 1..Money.MAX_AMOUNT_CENTS) return TicketError.INVALID_AMOUNT
        var error: TicketError? = null
        repository.update { stored ->
            val state = stored.forDrawAt(clock.now().toEpochMilliseconds())
            val existing = state.tickets.firstOrNull { it.number == number }
            when {
                existing == null -> state.copy(tickets = state.tickets + Ticket(number, amountCents))
                existing.amountCents + amountCents > Money.MAX_AMOUNT_CENTS -> {
                    error = TicketError.INVALID_AMOUNT
                    state
                }
                else ->
                    state.copy(
                        tickets =
                            state.tickets.map {
                                if (it.number == number) it.copy(amountCents = it.amountCents + amountCents) else it
                            },
                    )
            }
        }
        return error
    }
}
