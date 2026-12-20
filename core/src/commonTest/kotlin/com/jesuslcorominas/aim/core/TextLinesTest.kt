package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.scan.TextBox
import com.jesuslcorominas.aim.core.scan.TextLines
import kotlin.test.Test
import kotlin.test.assertEquals

class TextLinesTest {
    @Test
    fun piecesOnTheSameRowBecomeOneLineInReadingOrder() {
        val boxes =
            listOf(
                TextBox("2 €", 300f, 52f, 340f, 72f),
                TextBox("DONATIVO 0,50 €", 10f, 100f, 200f, 120f),
                TextBox("Nº 67890", 10f, 50f, 120f, 70f),
                TextBox("PARTICIPACIÓN", 10f, 0f, 200f, 30f),
            )

        assertEquals(listOf("PARTICIPACIÓN", "Nº 67890 2 €", "DONATIVO 0,50 €"), TextLines.merge(boxes))
    }

    @Test
    fun blankPiecesAreDropped() {
        assertEquals(emptyList(), TextLines.merge(listOf(TextBox(" ", 0f, 0f, 1f, 1f))))
    }
}
