package com.jesuslcorominas.aim.ui

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.ui.tickets.TicketsUiMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TicketsUiMapperTest {
    @Test
    fun prizeTexts() {
        val pending = TicketsUiMapper.item(Ticket("00001", 2_000), DrawStatus.UNKNOWN)
        assertEquals("Pendiente de comprobar", pending.prize)
        assertFalse(pending.won)
        assertEquals(
            "Sin premio por ahora",
            TicketsUiMapper.item(Ticket("00001", 2_000, 0), DrawStatus.IN_PROGRESS).prize,
        )
        assertEquals("Sin premio", TicketsUiMapper.item(Ticket("00001", 2_000, 0), DrawStatus.OFFICIAL).prize)
        val refund = TicketsUiMapper.item(Ticket("00001", 500, 2_000), DrawStatus.OFFICIAL)
        assertEquals("Reintegro · 5 €", refund.prize)
        assertTrue(refund.won)
        assertEquals(
            "¡Premio! 100.000 €",
            TicketsUiMapper.item(Ticket("00001", 2_000, 10_000_000), DrawStatus.OFFICIAL).prize,
        )
    }

    @Test
    fun statusTexts() {
        val now = 10 * 60_000L
        assertEquals("Aún sin comprobar", TicketsUiMapper.status(AppState(), now))
        assertEquals(
            "Sorteo en curso · comprobado hace 3 min",
            TicketsUiMapper.status(
                AppState(drawStatus = DrawStatus.IN_PROGRESS, lastCheckEpochMillis = now - 3 * 60_000),
                now,
            ),
        )
        assertEquals(
            "El sorteo no ha empezado · comprobado ahora",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.NOT_STARTED, lastCheckEpochMillis = now), now),
        )
        assertEquals(
            "Sorteo terminado · lista provisional · no se pudo comprobar, se reintentará",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.PROVISIONAL, lastCheckFailed = true), now),
        )
        assertEquals(
            "Lista oficial de premios",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.OFFICIAL), now),
        )
    }

    @Test
    fun totalsAndLiveFlag() {
        val state =
            AppState(
                listOf(Ticket("00001", 2_000, 2_000), Ticket("00002", 500), Ticket("00003", 1_000, 0)),
                DrawStatus.IN_PROGRESS,
            )
        val ui = TicketsUiMapper.map(state, 0)
        assertEquals("35 €", ui.totalPlayed)
        assertEquals("20 €", ui.totalWon)
        assertTrue(ui.live)
    }

    @Test
    fun errorsAndFormAmounts() {
        TicketError.entries.forEach { assertTrue(TicketsUiMapper.error(it).isNotBlank()) }
        assertEquals("1250", TicketsUiMapper.amountForForm(125_000))
        assertEquals("2,50", TicketsUiMapper.amountForForm(250))
    }

    @Test
    fun notificationTexts() {
        val prize = PrizeNotification("07834", 2_000, 125_000)
        assertEquals("¡El 07834 tiene premio!", NotificationText.title(prize))
        assertEquals("Por tus 20 € te tocan 1.250 €.", NotificationText.body(prize))
    }
}
