package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.scan.ScanResult
import com.jesuslcorominas.aim.core.scan.ScannedNumber
import com.jesuslcorominas.aim.core.scan.TicketKind
import com.jesuslcorominas.aim.core.scan.TicketTextParser
import kotlin.test.Test
import kotlin.test.assertEquals

// The texts imitate what OCR returns from tickets. Most are written by hand; the ones named "real" are what
// ML Kit read from a photo of a real papeleta, with the association's name changed.
class TicketTextParserTest {
    private fun parse(text: String) = TicketTextParser.parse(text.trimIndent().lines())

    @Test
    fun officialDecimoPlaysTwentyEuros() {
        val result =
            parse(
                """
                LOTERÍA NACIONAL
                SORTEO EXTRAORDINARIO DE NAVIDAD
                22 DE DICIEMBRE DE 2026
                07834
                SERIE 155 FRACCIÓN 4
                20 EUROS EL DÉCIMO
                SORTEO 102/26
                5102601035999000000
                """,
            )

        assertEquals(ScanResult(TicketKind.DECIMO, listOf(ScannedNumber("07834", 2_000))), result)
    }

    @Test
    fun spacedDigitsAndLetterOAreRead() {
        val result =
            parse(
                """
                LOTERIA NACIONAL · DECIMO
                O 7 8 3 4
                """,
            )

        assertEquals(listOf(ScannedNumber("07834", 2_000)), result.numbers)
    }

    @Test
    fun letterOAmongDigitsIsAZero() {
        assertEquals(listOf(ScannedNumber("07830", 2_000)), parse("DÉCIMO\n0783O").numbers)
    }

    @Test
    fun billetePlaysTwoHundredEuros() {
        val result = parse("LOTERÍA NACIONAL\nBILLETE 200 EUROS\n61290")

        assertEquals(ScanResult(TicketKind.BILLETE, listOf(ScannedNumber("61290", 20_000))), result)
    }

    @Test
    fun participationWithDonationPlaysOnlyWhatItSays() {
        val result =
            parse(
                """
                PEÑA EL BOTIJO · C/ MAYOR 3 · 28001 MADRID
                LOTERÍA NACIONAL · SORTEO DE NAVIDAD
                Nº 45678
                JUEGA 4,00 € DEL NÚMERO
                DONATIVO 1,00 €
                PRECIO 5,00 €
                """,
            )

        assertEquals(TicketKind.PARTICIPACION, result.kind)
        assertEquals(listOf(ScannedNumber("45678", 400)), result.numbers)
        assertEquals(100, result.donationCents)
    }

    @Test
    fun playedIsPriceMinusDonationWhenNotSaid() {
        val result =
            parse(
                """
                ASOCIACIÓN DE VECINOS
                NÚMERO 11111
                PRECIO 3 €
                DONATIVO
                0,60 €
                """,
            )

        assertEquals(listOf(ScannedNumber("11111", 240)), result.numbers)
        assertEquals(60, result.donationCents)
    }

    @Test
    fun severalNumbersWithTheSameAmountEach() {
        val result =
            parse(
                """
                CLUB DEPORTIVO · PARTICIPACIÓN
                NÚMEROS 12345 - 67890 - 00321
                JUEGA 2 EUROS EN CADA NÚMERO
                DONATIVO 0,50 €
                """,
            )

        assertEquals(
            listOf(ScannedNumber("12345", 200), ScannedNumber("67890", 200), ScannedNumber("00321", 200)),
            result.numbers,
        )
        assertEquals(null, result.totalPlayedCents)
    }

    @Test
    fun severalNumbersWithTheirOwnAmounts() {
        val result =
            parse(
                """
                PARTICIPACIÓN COLEGIO SAN JOSÉ
                Nº 12345 JUEGA 1,50 €
                Nº 67890 2 €
                DONATIVO 0,50 €
                """,
            )

        assertEquals(listOf(ScannedNumber("12345", 150), ScannedNumber("67890", 200)), result.numbers)
    }

    @Test
    fun aTotalThatDoesNotSayHowItSplitsIsLeftToTheUser() {
        val result =
            parse(
                """
                PAPELETA PEÑA LA AMISTAD
                NÚMEROS 12345 67890
                JUEGA 4 €
                DONATIVO 1 €
                """,
            )

        assertEquals(listOf(ScannedNumber("12345", null), ScannedNumber("67890", null)), result.numbers)
        assertEquals(400, result.totalPlayedCents)
    }

    @Test
    fun postcodesPhonesAndAmountsAreNotNumbers() {
        val result =
            parse(
                """
                PARTICIPACIÓN
                TEL. 91234 567
                C.P. 28001
                CIF G12345678
                98765
                PREMIO AL NÚMERO: 10000 € POR EURO
                JUEGA 5 €
                """,
            )

        assertEquals(listOf(ScannedNumber("98765", 500)), result.numbers)
    }

    @Test
    fun nothingReadGivesNoNumbers() {
        assertEquals(ScanResult(TicketKind.UNKNOWN, emptyList()), parse("hola\nmundo"))
    }

    @Test
    fun realPapeletaWithSpelledNumberAmountInWordsAndSerial() {
        val result =
            parse(
                """
                LOTERIA NACIONAL
                C D SORTEO EXTRAORDINARI0 DE NAVIDAD
                444 76
                COLEGIO DE EJEMPLO
                CUATRO CUATRO CUATRO SIETE SEIS
                El portador de la presente participación juega
                DOS Euros con CINCUENTA Centimos en el número arriba indicado
                para el sorteo que se celebrarå el 22 de Diciembre de 2026
                Depositario:
                EI Club
                Club Deportivo Ejemplo N° Participación
                La Ejemplar 02018
                DONATIVO: 0,50 € TOTAL: 3,00 €
                Caduca a los tres meses
                Toda participación rota, deteriorada, sin numerar o enmendada será nula
                """,
            )

        assertEquals(
            ScanResult(TicketKind.PARTICIPACION, listOf(ScannedNumber("44476", 250)), donationCents = 50),
            result,
        )
    }

    @Test
    fun serialOnTheLineBelowItsLabelIsNotANumberOfTheDraw() {
        val result =
            parse(
                """
                PARTICIPACIÓN
                45121
                Nº PARTICIPACIÓN
                02018
                JUEGA 5 €
                """,
            )

        assertEquals(listOf(ScannedNumber("45121", 500)), result.numbers)
    }

    @Test
    fun numberSplitAtRandomByOcrIsRead() {
        val result =
            parse(
                """
                PARTICIPACIÓN
                444 76
                PRECIO 3 € DONATIVO 0,50 €
                """,
            )

        assertEquals(listOf(ScannedNumber("44476", 250)), result.numbers)
    }

    @Test
    fun donationOnTheLineAfterJuegaIsNotPlayed() {
        val result =
            parse(
                """
                PARTICIPACIÓN
                12345
                El portador de la presente participación juega
                DONATIVO: 0,50 € TOTAL: 3,00 €
                """,
            )

        assertEquals(
            ScanResult(TicketKind.PARTICIPACION, listOf(ScannedNumber("12345", 250)), donationCents = 50),
            result,
        )
    }

    @Test
    fun totalMinusDonationIsPlayed() {
        val result = parse("NÚMERO 12345\nDONATIVO: 1 € TOTAL: 6 €")

        assertEquals(listOf(ScannedNumber("12345", 500)), result.numbers)
    }
}
