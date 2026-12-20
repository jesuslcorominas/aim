package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.scan.SpanishWords
import kotlin.test.Test
import kotlin.test.assertEquals

class SpanishWordsTest {
    @Test
    fun centsAfterConAreRead() {
        assertEquals(250L, SpanishWords.amountCents("DOS EUROS CON CINCUENTA CÉNTIMOS"))
    }

    @Test
    fun centsAfterYAreRead() {
        assertEquals(250L, SpanishWords.amountCents("DOS EUROS Y CINCUENTA CÉNTIMOS"))
    }
}
