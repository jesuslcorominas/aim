package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.Ticket

/**
 * This state as it counts for the draw that matters at [epochMillis]. When it belongs to a previous
 * draw, that one goes to the history and only the numbers, what is played on them and their notes
 * remain. When it already belongs to this draw it is this same instance.
 *
 * A state of a later draw is left as it is: the clock of the device went back, and nothing is
 * archived nor forgotten because of that.
 */
fun AppState.forDrawAt(
    epochMillis: Long,
    drawYear: (epochMillis: Long) -> Int = DrawCalendar::drawYear,
): AppState {
    val year = drawYear(epochMillis)
    val own = ownDrawYear() ?: return copy(drawYear = year)
    if (own >= year) return this
    return AppState(
        // The notes go on with the number; the photo was of last year's ticket.
        tickets = tickets.map { Ticket(it.number, it.amountCents, notes = it.notes) },
        drawYear = year,
        history = if (tickets.isEmpty()) history else history.archiving(PastDraw(own, tickets, drawStatus)),
    )
}

/**
 * Year of the draw this state belongs to, null when there is no way to know. Without a stored year it
 * comes from the last check, which is about the last draw begun by then: version 1.0.2 could still
 * check the draw of December until June.
 */
internal fun AppState.ownDrawYear(): Int? = drawYear ?: lastCheckEpochMillis?.let(DrawCalendar::lastStartedDrawYear)

/**
 * Adds [draw]. Its year may be there already, when the clock of the device went ahead and back: then
 * [draw] updates it, without losing the numbers and prizes archived the first time.
 */
private fun List<PastDraw>.archiving(draw: PastDraw): List<PastDraw> {
    val before = firstOrNull { it.year == draw.year }
    val archivedBefore = before?.tickets.orEmpty().associateBy { it.number }
    val tickets =
        draw.tickets.map {
            Ticket(it.number, it.amountCents, it.prizePerDecimoCents ?: archivedBefore[it.number]?.prizePerDecimoCents)
        }
    val numbers = tickets.map { it.number }.toSet()
    val merged =
        PastDraw(
            year = draw.year,
            tickets = tickets + archivedBefore.values.filter { it.number !in numbers },
            drawStatus = maxOf(draw.drawStatus, before?.drawStatus ?: DrawStatus.UNKNOWN),
        )
    return filter { it.year != draw.year } + merged
}

/**
 * Whether the draw has to be followed at [epochMillis]: it is on, within the automatic window (until
 * 14:30), there are numbers and its official list is not in yet.
 */
fun AppState.isWatchDue(epochMillis: Long): Boolean =
    tickets.isNotEmpty() &&
        DrawCalendar.upcomingDrawStart(epochMillis) == null &&
        !DrawCalendar.isAutoCheckOver(epochMillis) &&
        forDrawAt(epochMillis).drawStatus != DrawStatus.OFFICIAL
