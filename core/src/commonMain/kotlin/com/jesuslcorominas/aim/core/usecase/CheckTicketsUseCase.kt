package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.repository.LotteryRepository
import com.jesuslcorominas.aim.core.repository.PrizeNotifier
import com.jesuslcorominas.aim.core.repository.TicketRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.time.Clock

/**
 * Checks every number against the results and notifies the prizes.
 *
 * Numbers with a prize keep being checked, because a number can add prizes as the draw goes on
 * (a main prize plus the approximations, the hundred and the reintegro). A prize is notified the first
 * time it appears and again only when its amount changes.
 */
class CheckTicketsUseCase(
    private val tickets: TicketRepository,
    private val lottery: LotteryRepository,
    private val notifier: PrizeNotifier,
    private val clock: Clock = Clock.System,
    private val drawYear: (epochMillis: Long) -> Int = DrawCalendar::drawYear,
) {
    // The foreground loop and the background job may run at once; one check at a time.
    private val mutex = Mutex()

    sealed interface Outcome {
        data class Checked(
            val notified: List<PrizeNotification>,
        ) : Outcome

        data object NothingToCheck : Outcome

        data class Failed(
            val error: Throwable,
        ) : Outcome
    }

    suspend operator fun invoke(): Outcome =
        mutex.withLock {
            val numbers =
                tickets
                    .current()
                    .tickets
                    .map { it.number }
                    .toSet()
            if (numbers.isEmpty()) return@withLock Outcome.NothingToCheck
            val now = clock.now().toEpochMilliseconds()
            val results =
                try {
                    lottery.results(numbers, drawYear(now))
                } catch (e: CancellationException) {
                    throw e
                } catch (
                    @Suppress("TooGenericExceptionCaught") e: Exception,
                ) {
                    tickets.update { it.copy(lastCheckFailed = true) }
                    return@withLock Outcome.Failed(e)
                }

            val toNotify = mutableListOf<PrizeNotification>()
            tickets.update { state ->
                // Tickets added while the request was in flight get the results too when they are in them.
                val updated =
                    state.tickets.map { ticket ->
                        val withPrize =
                            if (ticket.number in numbers) {
                                ticket.copy(prizePerDecimoCents = results.prizesPerDecimoCents[ticket.number] ?: 0)
                            } else {
                                ticket
                            }
                        withPrize.notifyIfChanged(toNotify)
                    }
                state.copy(
                    tickets = updated,
                    drawStatus = results.status,
                    lastCheckEpochMillis = now,
                    lastCheckFailed = false,
                )
            }
            if (toNotify.isNotEmpty()) notifier.notify(toNotify)
            Outcome.Checked(toNotify)
        }

    private fun Ticket.notifyIfChanged(toNotify: MutableList<PrizeNotification>): Ticket {
        val prize = prizeCents ?: return this
        return when {
            prize > 0 && prize != notifiedPrizeCents -> {
                toNotify += PrizeNotification(number, amountCents, prize)
                copy(notifiedPrizeCents = prize)
            }
            // A prize withdrawn (a corrected provisional list) is notified again if it comes back.
            prize == 0L && notifiedPrizeCents != null -> copy(notifiedPrizeCents = null)
            else -> this
        }
    }
}
