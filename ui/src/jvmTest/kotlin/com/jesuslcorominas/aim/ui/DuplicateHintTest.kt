package com.jesuslcorominas.aim.ui

import com.jesuslcorominas.aim.ui.tickets.DuplicateHint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DuplicateHintTest {
    private val played = mapOf("12345" to 2_000L)

    @Test
    fun aNewNumberHasNoHint() {
        assertNull(DuplicateHint.forAdd("67890", "20", played))
        assertNull(DuplicateHint.forAdd("1234", "20", played))
    }

    @Test
    fun aNumberInTheListSaysWhatItWillAddUpTo() {
        assertEquals(
            "Ya tienes el 12345 con 20 €: se sumarán 2,50 € y quedará en 22,50 €.",
            DuplicateHint.forAdd("12345", "2,50", played),
        )
        assertEquals("Ya tienes el 12345 con 20 €: lo que pongas se sumará.", DuplicateHint.forAdd("12345", "", played))
    }

    @Test
    fun aNumberRepeatedInTheSamePapeletaIsWarned() {
        assertEquals(
            "El 67890 ya está más arriba: se sumarán los dos importes.",
            DuplicateHint.forAdd("67890", "5", played, listOf("67890" to "5")),
        )
        assertEquals(
            "Ya tienes el 12345 con 20 € y también está más arriba: se sumará todo y quedará en 30 €.",
            DuplicateHint.forAdd("12345", "5", played, listOf("12345" to "5")),
        )
    }

    @Test
    fun editingToAnotherNumberOfTheListIsWarned() {
        assertNull(DuplicateHint.forEdit("12345", "12345", played))
        assertNull(DuplicateHint.forEdit("67890", "11111", played))
        assertEquals(
            "Ya tienes el 12345 en la lista: edita ese o elige otro número.",
            DuplicateHint.forEdit("67890", "12345", played),
        )
    }
}
