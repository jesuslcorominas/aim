package com.jesuslcorominas.aim.core.usecase

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.Ticket

/**
 * This state as it counts for the draw that matters at [epochMillis]. When the last check belongs to
 * another draw, only the numbers and what is played on them remain; otherwise it is this same instance.
 */
fun AppState.forDrawAt(
    epochMillis: Long,
    drawYear: (epochMillis: Long) -> Int = DrawCalendar::drawYear,
): AppState {
    val last = lastCheckEpochMillis
    return if (last == null || drawYear(last) == drawYear(epochMillis)) {
        this
    } else {
        AppState(tickets = tickets.map { Ticket(it.number, it.amountCents) })
    }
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
