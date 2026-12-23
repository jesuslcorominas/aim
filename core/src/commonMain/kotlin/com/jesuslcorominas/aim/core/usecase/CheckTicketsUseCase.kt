package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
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
 * time it appears and again only when its amount changes. The first check of a new draw archives the
 * previous one.
 *
 * A check that gets results also reads the summary of the main prizes, apart: whatever happens to it, the
 * check of the numbers stays as it is.
 */
class CheckTicketsUseCase(
    private val tickets: TicketRepository,
    private val lottery: LotteryRepository,
    private val notifier: PrizeNotifier,
    private val clock: Clock = Clock.System,
    private val drawYear: (epochMillis: Long) -> Int = DrawCalendar::drawYear,
    private val upcomingDrawStart: (epochMillis: Long) -> Long? = DrawCalendar::upcomingDrawStart,
    private val isAutoCheckOver: (epochMillis: Long) -> Boolean = DrawCalendar::isAutoCheckOver,
) {
    // The foreground loop and the background job may run at once; one check at a time.
    private val mutex = Mutex()

    sealed interface Outcome {
        data class Checked(
            val notified: List<PrizeNotification>,
        ) : Outcome

        data object NothingToCheck : Outcome

        /** The draw has not begun: nothing is requested until [startsAtEpochMillis]. */
        data class BeforeDraw(
            val startsAtEpochMillis: Long,
        ) : Outcome

        /**
         * The official list is in and every number has its prize: nothing is requested. A changed
         * amount is still notified, from the stored prize.
         */
        data class Final(
            val notified: List<PrizeNotification>,
        ) : Outcome

        /**
         * An automatic check after the automatic window of the draw (14:30 on the 22nd): nothing is
         * requested, stored or notified. Only a check the user asks for goes on.
         */
        data object OutsideWindow : Outcome

        data class Failed(
            val error: Throwable,
        ) : Outcome
    }

    /** [manual] is true when the user asks for the check; automatic checks stop at the end of the window. */
    suspend operator fun invoke(manual: Boolean = false): Outcome =
        mutex.withLock {
            val now = clock.now().toEpochMilliseconds()
            if (!manual && isAutoCheckOver(now)) return@withLock Outcome.OutsideWindow
            val year = drawYear(now)
            val current = currentForDrawAt(now)
            val numbers = current.tickets.map { it.number }.toSet()
            if (numbers.isEmpty()) return@withLock Outcome.NothingToCheck
            upcomingDrawStart(now)?.let { return@withLock Outcome.BeforeDraw(it) }
            if (current.isFinal(year)) {
                val notified = notifyStored()
                if (current.mainPrizes?.takeIf { it.year == year }?.isComplete != true) refreshMainPrizes(year)
                return@withLock Outcome.Final(notified)
            }
            val results =
                try {
                    lottery.results(numbers, year)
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
                    drawYear = year,
                )
            }
            if (toNotify.isNotEmpty()) notifier.notify(toNotify)
            if (results.status != DrawStatus.NOT_STARTED) refreshMainPrizes(year)
            Outcome.Checked(toNotify)
        }

    /** The stored state, archiving first (and storing it) what belongs to a previous draw. */
    private suspend fun currentForDrawAt(now: Long): AppState {
        val stored = tickets.current()
        if (stored.forDrawAt(now, drawYear) === stored) return stored
        return tickets.update { it.forDrawAt(now, drawYear) }
    }

    /** Reads and stores the main prizes of [year]. A failure is left out: the source already logged it. */
    private suspend fun refreshMainPrizes(year: Int) {
        val latest =
            try {
                lottery.mainPrizes(year)
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
            ) {
                null
            }
        if (latest == null || latest.year != year) return
        tickets.update { state ->
            state.copy(mainPrizes = state.mainPrizes?.takeIf { it.year == year }?.mergedWith(latest) ?: latest)
        }
    }

    private suspend fun notifyStored(): List<PrizeNotification> {
        val toNotify = mutableListOf<PrizeNotification>()
        tickets.update { state -> state.copy(tickets = state.tickets.map { it.notifyIfChanged(toNotify) }) }
        if (toNotify.isNotEmpty()) notifier.notify(toNotify)
        return toNotify
    }

    private fun AppState.isFinal(year: Int): Boolean =
        lastCheckEpochMillis != null &&
            drawStatus == DrawStatus.OFFICIAL &&
            ownDrawYear() == year &&
            tickets.all { it.prizePerDecimoCents != null }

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
