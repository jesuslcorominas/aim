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

    // Boxes as ML Kit gave them for a real papeleta: the huge printed number is twice as tall as the lines
    // around it and must not pull them into its own line.
    @Test
    fun aHugeNumberDoesNotSwallowTheSmallPrintAroundIt() {
        val boxes =
            listOf(
                TextBox("SORTEO EXTRAORDINARIO DE NAVIDAD", 1594f, 1855f, 2290f, 1946f),
                TextBox("444 76", 1557f, 1926f, 2408f, 2104f),
                TextBox("COLEGIO", 507f, 2032f, 913f, 2095f),
                TextBox("CUATRO CUATRO CUATRO SIETE SEIS", 1508f, 2079f, 2351f, 2161f),
                TextBox("El portador de la presente participación juega", 1494f, 2148f, 2377f, 2222f),
                TextBox("Club Deportivo", 759f, 2475f, 1346f, 2557f),
                TextBox("N° Participación", 2377f, 2494f, 2598f, 2533f),
                TextBox("02018", 2423f, 2560f, 2604f, 2616f),
                TextBox("DONATIVO: 0,50 € TOTAL: 3,00 €", 1983f, 2632f, 2606f, 2671f),
                TextBox("Los premios por décimo", 182f, 2646f, 2262f, 2744f),
            )

        assertEquals(
            listOf(
                "SORTEO EXTRAORDINARIO DE NAVIDAD",
                "444 76",
                "COLEGIO",
                "CUATRO CUATRO CUATRO SIETE SEIS",
                "El portador de la presente participación juega",
                "Club Deportivo N° Participación",
                "02018",
                "DONATIVO: 0,50 € TOTAL: 3,00 €",
                "Los premios por décimo",
            ),
            TextLines.merge(boxes),
        )
    }
}
