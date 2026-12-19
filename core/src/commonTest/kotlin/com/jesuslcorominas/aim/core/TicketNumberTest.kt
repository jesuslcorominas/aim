package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.PrizeCalculator
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.util.TicketNumber
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TicketNumberTest {
    @Test
    fun validNumbersHaveFiveDigits() {
        assertTrue(TicketNumber.isValid("00573"))
        assertTrue(TicketNumber.isValid("99999"))
        assertFalse(TicketNumber.isValid("573"))
        assertFalse(TicketNumber.isValid("123456"))
        assertFalse(TicketNumber.isValid("12a45"))
    }

    @Test
    fun normalizesNumbersFromSources() {
        assertEquals("00573", TicketNumber.normalize("573"))
        assertEquals("12714", TicketNumber.normalize("012714"))
        assertNull(TicketNumber.normalize("100000"))
        assertNull(TicketNumber.normalize("x"))
    }

    @Test
    fun prizeIsProportionalToTheAmountPlayed() {
        assertEquals(40_000_000, PrizeCalculator.prizeFor(40_000_000, 2_000))
        assertEquals(10_000_000, PrizeCalculator.prizeFor(40_000_000, 500))
        assertEquals(400_000_000, PrizeCalculator.prizeFor(40_000_000, 20_000))
        assertEquals(500, PrizeCalculator.prizeFor(2_000, 500))
    }

    @Test
    fun ticketPrizeIsNullUntilChecked() {
        assertNull(Ticket("00001", 2_000).prizeCents)
        assertEquals(0, Ticket("00001", 2_000, prizePerDecimoCents = 0).prizeCents)
        assertEquals(1_000, Ticket("00001", 1_000, prizePerDecimoCents = 2_000).prizeCents)
    }
}
