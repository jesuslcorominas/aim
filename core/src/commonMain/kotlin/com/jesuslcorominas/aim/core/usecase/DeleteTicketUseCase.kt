package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.repository.TicketRepository
import kotlin.time.Clock

class DeleteTicketUseCase(
    private val repository: TicketRepository,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(number: String): TicketResult {
        var error: TicketError? = null
        repository.update { stored ->
            val state = stored.forDrawAt(clock.now().toEpochMilliseconds())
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
