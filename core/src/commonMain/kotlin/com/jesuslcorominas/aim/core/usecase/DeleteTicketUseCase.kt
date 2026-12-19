package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.repository.TicketRepository

class DeleteTicketUseCase(
    private val repository: TicketRepository,
) {
    suspend operator fun invoke(number: String): TicketResult {
        var error: TicketError? = null
        repository.update { state ->
            if (state.tickets.none { it.number == number }) {
                error = TicketError.NOT_FOUND
                state
            } else {
                state.copy(tickets = state.tickets.filterNot { it.number == number })
            }
        }
        return error
    }
}
