package com.jesuslcorominas.aim.core.scan

/**
 * Numbers written in Spanish words, as papeletas print them: the number of the draw spelled digit by digit
 * ("CUATRO CUATRO CUATRO SIETE SEIS") and the amount played ("DOS EUROS CON CINCUENTA CÉNTIMOS").
 * Works on uppercase text; accents are ignored.
 */
internal object SpanishWords {
    private val digits =
        mapOf(
            "CERO" to 0,
            "UNO" to 1,
            "DOS" to 2,
            "TRES" to 3,
            "CUATRO" to 4,
            "CINCO" to 5,
            "SEIS" to 6,
            "SIETE" to 7,
            "OCHO" to 8,
            "NUEVE" to 9,
        )

    private val values =
        mapOf(
            "CERO" to 0,
            "UN" to 1,
            "UNO" to 1,
            "UNA" to 1,
            "DOS" to 2,
            "TRES" to 3,
            "CUATRO" to 4,
            "CINCO" to 5,
            "SEIS" to 6,
            "SIETE" to 7,
            "OCHO" to 8,
            "NUEVE" to 9,
            "DIEZ" to 10,
            "ONCE" to 11,
            "DOCE" to 12,
            "TRECE" to 13,
            "CATORCE" to 14,
            "QUINCE" to 15,
            "DIECISEIS" to 16,
            "DIECISIETE" to 17,
            "DIECIOCHO" to 18,
            "DIECINUEVE" to 19,
            "VEINTE" to 20,
            "VEINTIUN" to 21,
            "VEINTIUNO" to 21,
            "VEINTIUNA" to 21,
            "VEINTIDOS" to 22,
            "VEINTITRES" to 23,
            "VEINTICUATRO" to 24,
            "VEINTICINCO" to 25,
            "VEINTISEIS" to 26,
            "VEINTISIETE" to 27,
            "VEINTIOCHO" to 28,
            "VEINTINUEVE" to 29,
            "TREINTA" to 30,
            "CUARENTA" to 40,
            "CINCUENTA" to 50,
            "SESENTA" to 60,
            "SETENTA" to 70,
            "OCHENTA" to 80,
            "NOVENTA" to 90,
            "CIEN" to 100,
            "CIENTO" to 100,
            "DOSCIENTOS" to 200,
            "TRESCIENTOS" to 300,
            "CUATROCIENTOS" to 400,
            "QUINIENTOS" to 500,
            "SEISCIENTOS" to 600,
            "SETECIENTOS" to 700,
            "OCHOCIENTOS" to 800,
            "NOVECIENTOS" to 900,
        )

    private const val NUMBER_LENGTH = 5

    /** Every run of exactly five spelled digits in the line, as the number it spells ("44476"). */
    fun spelledNumbers(line: String): List<String> {
        val runs = mutableListOf<String>()
        var run = StringBuilder()
        (tokens(line) + "").forEach { token ->
            val digit = digits[token]
            if (digit != null) {
                run.append(digit)
            } else {
                if (run.length == NUMBER_LENGTH) runs += run.toString()
                run = StringBuilder()
            }
        }
        return runs
    }

    /** The first amount written in words ("DOS EUROS CON CINCUENTA CÉNTIMOS" = 250), in cents. */
    fun amountCents(line: String): Long? {
        val words = tokens(line)
        val euroAt = words.indexOfFirst { it == "EURO" || it == "EUROS" }
        if (euroAt < 0) return null
        val euros = valueEndingAt(words, euroAt - 1) ?: return null
        val cents =
            if (words.getOrNull(euroAt + 1) == "CON" || words.getOrNull(euroAt + 1) == "Y") {
                val centAt = words.indexOfFirst { it == "CENTIMO" || it == "CENTIMOS" }
                if (centAt > euroAt + 2) valueEndingAt(words, centAt - 1) ?: 0 else 0
            } else {
                0
            }
        return euros * 100L + cents
    }

    // The value of the number words (joined by "Y") that end at [end]: "TREINTA Y CINCO" = 35.
    private fun valueEndingAt(
        words: List<String>,
        end: Int,
    ): Int? {
        var index = end
        var total = 0
        var found = false
        while (index >= 0) {
            val word = words[index]
            val value = values[word]
            when {
                value != null -> {
                    total += value
                    found = true
                }
                word == "Y" && found -> Unit
                else -> break
            }
            index--
        }
        return total.takeIf { found }
    }

    private fun tokens(line: String): List<String> =
        plain(line)
            .split(Regex("""[^A-Z]+"""))
            .filter { it.isNotEmpty() }

    private fun plain(text: String): String =
        text
            .uppercase()
            .replace('Á', 'A')
            .replace('É', 'E')
            .replace('Í', 'I')
            .replace('Ó', 'O')
            .replace('Ú', 'U')
            .replace('Ü', 'U')
}
