package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.repository.TicketRepository
import kotlin.time.Clock

/** Sets the photo of a number, or takes it away with null. The file itself belongs to the presentation layer. */
class SetTicketPhotoUseCase(
    private val repository: TicketRepository,
    private val clock: Clock = Clock.System,
) {
    suspend operator fun invoke(
        number: String,
        photo: String?,
    ): TicketResult {
        var error: TicketError? = null
        repository.update { stored ->
            val state = stored.forDrawAt(clock.now().toEpochMilliseconds())
            if (state.tickets.none { it.number == number }) {
                error = TicketError.NOT_FOUND
                state
            } else {
                state.copy(tickets = state.tickets.map { if (it.number == number) it.copy(photo = photo) else it })
            }
        }
        return error
    }
}
