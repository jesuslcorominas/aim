package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.util.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MoneyTest {
    @Test
    fun formatsWholeEurosWithThousandsSeparator() {
        assertEquals("0 €", Money.format(0))
        assertEquals("20 €", Money.format(2_000))
        assertEquals("1.250 €", Money.format(125_000))
        assertEquals("400.000 €", Money.format(40_000_000))
        assertEquals("1.000.000 €", Money.format(100_000_000))
    }

    @Test
    fun formatsCentsWithComma() {
        assertEquals("2,50 €", Money.format(250))
        assertEquals("0,05 €", Money.format(5))
        assertEquals("-3,10 €", Money.format(-310))
    }

    @Test
    fun parsesWhatTheUserTypes() {
        assertEquals(2_000, Money.parse("20"))
        assertEquals(250, Money.parse("2,5"))
        assertEquals(250, Money.parse("2.50"))
        assertEquals(2_000, Money.parse(" 20 € "))
        assertEquals(100_000, Money.parse("1.000"))
    }

    @Test
    fun rejectsInvalidAmounts() {
        assertNull(Money.parse(""))
        assertNull(Money.parse("0"))
        assertNull(Money.parse("abc"))
        assertNull(Money.parse("2,505"))
        assertNull(Money.parse("-5"))
        assertNull(Money.parse("20001"))
        assertEquals(Money.MAX_AMOUNT_CENTS, Money.parse("20000"))
    }
}
