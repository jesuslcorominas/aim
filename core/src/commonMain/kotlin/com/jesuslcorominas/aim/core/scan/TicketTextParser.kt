package com.jesuslcorominas.aim.core.scan

import com.jesuslcorominas.aim.core.model.PrizeCalculator
import com.jesuslcorominas.aim.core.util.Money

/** What kind of paper the photo shows. */
enum class TicketKind {
    /** Official décimo of Loterías y Apuestas del Estado: one number, 20 €. */
    DECIMO,

    /** Official billete (ten décimos): one number, 200 €. */
    BILLETE,

    /** Participation or papeleta sold by a club or association: one or more numbers, maybe a donation. */
    PARTICIPACION,

    UNKNOWN,
}

/** A number read from the photo and the amount played on it, null when the text does not say it. */
data class ScannedNumber(
    val number: String,
    val amountCents: Long?,
)

data class ScanResult(
    val kind: TicketKind,
    val numbers: List<ScannedNumber>,
    /** Donation of a papeleta: paid but not played. */
    val donationCents: Long? = null,
    /** Amount played in all, when the text gives it without saying how it splits among the numbers. */
    val totalPlayedCents: Long? = null,
)

/**
 * Reads the numbers and amounts from the text recognised in a photo of a ticket.
 *
 * Heuristics, because every association prints its papeletas its own way; the user always reviews
 * the result before anything is saved. Assumptions:
 * - The number of the draw has 5 digits. OCR may space the digits ("0 7 8 3 4") or read O as 0.
 * - Postcodes, phones and tax ids also have 5+ digits: lines that name them are skipped, and longer
 *   digit runs (barcodes, serials) never count.
 * - A number spelled digit by digit ("CUATRO CUATRO CUATRO SIETE SEIS") is the most reliable reading of
 *   the big printed number, whose digits OCR often spaces at random ("444 76").
 * - A 5-digit number labelled as the papeleta's own serial ("Nº Participación", "Nº Papeleta"), on its line
 *   or the line above, is not a number of the draw.
 * - "Juega X €" (X may be in words: "DOS EUROS CON CINCUENTA CÉNTIMOS", maybe on the next line) is what is
 *   played; "en cada número" / "por número" makes it per number.
 * - "Donativo X €" is not played; with "Precio X €" or "Total X €" and the donation, played = price - donation.
 * - A décimo plays 20 € and a billete 200 €, whatever else is printed.
 */
object TicketTextParser {
    private val amountPattern = Regex("""(\d{1,5}(?:[.,]\d{1,2})?)\s*(?:€|EUROS?\b|EUR\b)""")
    private val amountBeforePattern = Regex("""€\s*(\d{1,5}(?:[.,]\d{1,2})?)""")

    // 5 digits not touching other digits, or 5 digits each spaced by one blank ("0 7 8 3 4").
    private val numberPattern =
        Regex("""(?<![\d.,])\d{5}(?![\d.,])|(?<![\d.,])(?<!\d )\d(?: \d){4}(?![\d.,])(?! \d)""")
    private val ocrToken = Regex("""\b[\dO]{5}\b|\b[\dO](?: [\dO]){4}\b""")
    private const val MIN_DIGITS_IN_OCR_TOKEN = 3
    private val skipLines = listOf("TEL", "TLF", "C.P", "CP ", "C/P", "CIF", "NIF", "N.I.F", "C.I.F", "MOVIL", "MÓVIL")
    private val numberHints = listOf("Nº", "N°", "NUM", "NÚM", "NUMERO", "NÚMERO", "NÚMEROS", "NUMEROS")

    // "Nº PARTICIPACIÓN", "PAPELETA Nº", "Nº DE TALONARIO": the papeleta's own serial, next to a number sign.
    private val serialLabel =
        Regex(
            """(?:N\.?[º°]|NÚM\.|NUM\.)\s*(?:DE\s+)?(?:PARTICIPACI|PAPELETA|TALONARIO|BOLETO|REFERENCIA)""" +
                """|(?:PARTICIPACI[ÓO]N|PAPELETA|TALONARIO|BOLETO|REFERENCIA)\s*(?:N\.?[º°]|NÚM\.|NUM\.)""",
        )

    // A line holding only digits and blanks with five digits in all: a big number OCR split at random ("444 76").
    private val spacedOnly = Regex("""^[\d ]+$""")

    fun parse(lines: List<String>): ScanResult {
        val text = lines.map { normalize(it) }.filter { it.isNotBlank() }
        val all = text.joinToString("\n")
        val kind = kind(all)
        val numbers = numbers(text)
        return when (kind) {
            TicketKind.DECIMO, TicketKind.BILLETE -> {
                val amount = if (kind == TicketKind.DECIMO) PrizeCalculator.DECIMO_PRICE_CENTS else BILLETE_CENTS
                ScanResult(kind, numbers.take(1).map { ScannedNumber(it, amount) })
            }
            else -> participation(kind, text, numbers)
        }
    }

    private fun participation(
        kind: TicketKind,
        text: List<String>,
        numbers: List<String>,
    ): ScanResult {
        val donation = amountAfter(text, "DONATIVO")
        val price =
            amountAfter(text, "PRECIO") ?: amountAfter(text, "IMPORTE") ?: amountAfter(text, "VALOR")
                ?: amountAfter(text, "TOTAL")
        val playIndex = text.indexOfFirst { "JUEGA" in it }
        val playLine = text.getOrNull(playIndex)
        // The amount may follow on the next line ("... participación juega" / "DOS EUROS CON ..."),
        // unless that line is the donation or the price, which are not what is played.
        val played =
            playLine?.let {
                firstAmount(
                    it.substringAfter("JUEGA"),
                ) ?: text
                    .getOrNull(playIndex + 1)
                    ?.takeIf { next -> PRICE_WORDS.none { it in next } }
                    ?.let(::firstAmount)
            }
        val perNumber =
            playLine != null && (" CADA" in playLine || "POR NÚMERO" in playLine || "POR NUMERO" in playLine)
        val total =
            played?.takeUnless { perNumber }
                ?: if (played == null &&
                    price != null &&
                    donation != null &&
                    price > donation
                ) {
                    price - donation
                } else {
                    null
                }

        // An amount on the same line as a single number, and nothing else said about the line, is that number's.
        val onLine =
            numbers.associateWith { number ->
                text
                    .firstOrNull { line -> number in digitsOf(line) }
                    ?.takeIf { line -> DONATIVO_WORDS.none { it in line } && numberPattern.findAll(line).count() == 1 }
                    ?.let { firstAmount(it) }
            }

        val scanned =
            numbers.map { number ->
                val amount =
                    when {
                        perNumber -> played
                        numbers.size == 1 -> total ?: onLine[number]
                        else -> onLine[number]
                    }
                ScannedNumber(number, amount)
            }
        val unassigned = total?.takeIf { numbers.size > 1 && scanned.any { it.amountCents == null } }
        return ScanResult(kind, scanned, donation, unassigned)
    }

    private fun kind(all: String): TicketKind =
        when {
            "PARTICIPA" in all || "DONATIVO" in all || "JUEGA" in all || "PAPELETA" in all -> TicketKind.PARTICIPACION
            "BILLETE" in all && "DÉCIMO" !in all && "DECIMO" !in all -> TicketKind.BILLETE
            "DÉCIMO" in all || "DECIMO" in all || "FRACCI" in all || "SERIE" in all -> TicketKind.DECIMO
            else -> TicketKind.UNKNOWN
        }

    private fun numbers(text: List<String>): List<String> {
        val spelled = text.flatMap { SpanishWords.spelledNumbers(it) }.distinct()
        if (spelled.isNotEmpty()) return spelled
        val candidates =
            text
                .withIndex()
                .filterNot { (_, line) -> skipLines.any { it in line } }
                .filterNot { (index, line) -> isSerial(line) || isSerialLabel(text.getOrNull(index - 1)) }
                .flatMap { (_, line) -> numbersIn(line).map { line to it } }
                .filterNot { (line, number) -> isAmount(line, number) }
        val hinted = candidates.filter { (line, _) -> numberHints.any { it in line } }
        return (hinted.ifEmpty { candidates }).map { it.second }.distinct()
    }

    private fun numbersIn(line: String): List<String> {
        val found = numberPattern.findAll(line).map { it.value.filter(Char::isDigit) }.toList()
        val digits = line.filter(Char::isDigit)
        return if (found.isEmpty() && spacedOnly.matches(line.trim()) && digits.length == NUMBER_LENGTH) {
            listOf(digits)
        } else {
            found
        }
    }

    // "Nº PARTICIPACIÓN 02018": the papeleta's own serial.
    private fun isSerial(line: String): Boolean = serialLabel.containsMatchIn(line)

    // A label alone on its line, with the serial on the next one.
    private fun isSerialLabel(line: String?): Boolean = line != null && isSerial(line) && line.none(Char::isDigit)

    // "10000 €" is an amount, not a number of the draw.
    private fun isAmount(
        line: String,
        number: String,
    ): Boolean = amountPattern.findAll(line).any { it.groupValues[1].filter(Char::isDigit) == number }

    private fun amountAfter(
        text: List<String>,
        keyword: String,
    ): Long? {
        val index = text.indexOfFirst { keyword in it }
        if (index < 0) return null
        // The amount may sit on the next line ("DONATIVO" / "1 €").
        return firstAmount(text[index].substringAfter(keyword)) ?: text.getOrNull(index + 1)?.let { firstAmount(it) }
    }

    private fun firstAmount(text: String): Long? {
        val raw = amountPattern.find(text)?.groupValues?.get(1) ?: amountBeforePattern.find(text)?.groupValues?.get(1)
        return raw?.let { Money.parse(it) } ?: SpanishWords.amountCents(text)
    }

    private fun digitsOf(line: String) = line.filter { it.isDigit() }

    // Uppercase, and an O read among digits ("O7834") turned into 0.
    private fun normalize(line: String): String =
        ocrToken.replace(line.uppercase()) { match ->
            val token = match.value
            if (token.count { it.isDigit() } >= MIN_DIGITS_IN_OCR_TOKEN) token.replace('O', '0') else token
        }

    private val DONATIVO_WORDS = listOf("DONATIVO", "PRECIO", "IMPORTE", "VALOR")
    private val PRICE_WORDS = DONATIVO_WORDS + "TOTAL"
    private const val BILLETE_CENTS = 20_000L
    private const val NUMBER_LENGTH = 5
}
