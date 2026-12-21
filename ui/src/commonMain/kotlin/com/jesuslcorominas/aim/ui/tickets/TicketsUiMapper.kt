package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PrizeCalculator
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.core.util.Money

/** Turns the domain state into the texts of the screen (Spanish only for now). */
object TicketsUiMapper {
    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MINUTES_PER_HOUR = 60L
    private const val MINUTES_PER_DAY = 1_440L

    fun map(
        state: AppState,
        nowEpochMillis: Long,
        sort: TicketSort = TicketSort.DEFAULT,
    ): TicketsUiState {
        // The prizes of a previous draw are not shown, even before the first check forgets them.
        val current = state.forDrawAt(nowEpochMillis)
        return TicketsUiState(
            items = current.tickets.sortedWith(sort.comparator).map { item(it, current.drawStatus) },
            playedByNumber = current.tickets.associate { it.number to it.amountCents },
            totalPlayed = Money.format(current.tickets.sumOf { it.amountCents }),
            totalWon = Money.format(current.tickets.sumOf { it.prizeCents ?: 0 }),
            status = status(current, nowEpochMillis),
            live = current.drawStatus == DrawStatus.IN_PROGRESS,
        )
    }

    fun item(
        ticket: Ticket,
        drawStatus: DrawStatus,
    ): TicketItem {
        val prize = ticket.prizeCents
        val text =
            when {
                prize == null -> "Pendiente de comprobar"
                prize > 0 && ticket.prizePerDecimoCents == PrizeCalculator.DECIMO_PRICE_CENTS ->
                    "Reintegro · ${Money.format(prize)}"
                prize > 0 -> "¡Premio! ${Money.format(prize)}"
                drawStatus in setOf(DrawStatus.PROVISIONAL, DrawStatus.OFFICIAL) -> "Sin premio"
                else -> "Sin premio por ahora"
            }
        return TicketItem(ticket.number, Money.format(ticket.amountCents), text, won = (prize ?: 0) > 0)
    }

    fun status(
        state: AppState,
        nowEpochMillis: Long,
    ): String {
        DrawCalendar.upcomingDrawStart(nowEpochMillis)?.let { return beforeDraw(it - nowEpochMillis) }
        val draw =
            when (state.drawStatus) {
                DrawStatus.UNKNOWN -> "Aún sin comprobar"
                DrawStatus.NOT_STARTED -> "El sorteo no ha empezado"
                DrawStatus.IN_PROGRESS -> "Sorteo en curso"
                DrawStatus.PROVISIONAL -> "Sorteo terminado · lista provisional"
                DrawStatus.OFFICIAL -> "Lista oficial de premios"
            }
        val last = state.lastCheckEpochMillis
        val check =
            when {
                state.lastCheckFailed -> "no se pudo comprobar, se reintentará"
                last == null -> null
                else -> {
                    val minutes = ((nowEpochMillis - last) / MILLIS_PER_MINUTE).coerceAtLeast(0)
                    if (minutes == 0L) "comprobado ahora" else "comprobado hace $minutes min"
                }
            }
        return listOfNotNull(draw, check).joinToString(" · ")
    }

    private fun beforeDraw(remainingMillis: Long): String {
        val minutes = (remainingMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
        val days = minutes / MINUTES_PER_DAY
        val hours = minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR
        val left =
            when {
                days > 1 -> "faltan $days días"
                days == 1L && hours > 0 -> "falta 1 día y $hours h"
                days == 1L -> "falta 1 día"
                hours > 0 -> "faltan $hours h ${minutes % MINUTES_PER_HOUR} min"
                else -> "faltan $minutes min"
            }
        return "El sorteo empieza el 22 de diciembre a las 9:00 · $left"
    }

    fun error(error: TicketError): String =
        when (error) {
            TicketError.INVALID_NUMBER -> "El número debe tener 5 cifras"
            TicketError.INVALID_AMOUNT -> "Introduce una cantidad entre 0,01 y 20.000 €"
            TicketError.DUPLICATED_NUMBER -> "Ese número ya está en la lista"
            TicketError.NOT_FOUND -> "Ese número ya no está en la lista"
        }

    /** Amount of a ticket as the form shows it ("20", "2,50"). */
    fun amountForForm(cents: Long): String = Money.format(cents).removeSuffix(" €").replace(".", "")
}
