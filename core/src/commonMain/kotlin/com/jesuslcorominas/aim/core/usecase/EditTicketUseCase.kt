package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.core.util.TicketNotes
import com.jesuslcorominas.aim.core.util.TicketNumber
import kotlin.time.Clock

/**
 * Changes the number, the amount or the notes of a ticket. A new number forgets the prize of the old one
 * (it is checked again in the next round) but keeps its photo and notes: it is the same ticket, mistyped.
 * A new amount keeps the prize and it is recalculated. Null [notes] leave them as they are.
 */
class EditTicketUseCase(
    private val repository: TicketRepository,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(
        originalNumber: String,
        number: String,
        amountCents: Long,
        notes: String? = null,
    ): TicketResult {
        if (!TicketNumber.isValid(number)) return TicketError.INVALID_NUMBER
        if (amountCents !in 1..Money.MAX_AMOUNT_CENTS) return TicketError.INVALID_AMOUNT
        val storedNotes = notes?.let { TicketNotes.normalize(it) ?: return TicketError.NOTES_TOO_LONG }
        var error: TicketError? = null
        repository.update { stored ->
            val state = stored.forDrawAt(clock.now().toEpochMilliseconds())
            when {
                state.tickets.none { it.number == originalNumber } -> {
                    error = TicketError.NOT_FOUND
                    state
                }
                number != originalNumber && state.tickets.any { it.number == number } -> {
                    error = TicketError.DUPLICATED_NUMBER
                    state
                }
                else ->
                    state.copy(
                        tickets =
                            state.tickets.map { ticket ->
                                when {
                                    ticket.number != originalNumber -> ticket
                                    number == originalNumber ->
                                        ticket.copy(amountCents = amountCents, notes = storedNotes ?: ticket.notes)
                                    else ->
                                        ticket.copy(
                                            number = number,
                                            amountCents = amountCents,
                                            prizePerDecimoCents = null,
                                            notifiedPrizeCents = null,
                                            notes = storedNotes ?: ticket.notes,
                                        )
                                }
                            },
                    )
            }
        }
        return error
    }
}
