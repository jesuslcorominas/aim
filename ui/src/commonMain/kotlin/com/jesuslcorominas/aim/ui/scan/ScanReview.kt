package com.jesuslcorominas.aim.ui.scan

import com.jesuslcorominas.aim.core.scan.ScanResult
import com.jesuslcorominas.aim.core.scan.TicketKind
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.ui.tickets.TicketsUiMapper

/** One editable row of the review: what was read, as the form shows it. */
data class ScanRow(
    val number: String,
    val amount: String,
)

/**
 * The numbers read from a photo, for the user to fix before saving. [id] changes with every scan so
 * the sheet starts from the read rows; [errors] go by row index.
 */
data class ScanReview(
    val id: Int,
    val title: String,
    val notes: List<String>,
    val rows: List<ScanRow>,
    val errors: Map<Int, String> = emptyMap(),
    /** The kept copy of the photo, for every number saved from it. */
    val photo: String? = null,
)

object ScanReviewMapper {
    fun map(
        id: Int,
        result: ScanResult,
    ): ScanReview {
        val title =
            when (result.kind) {
                TicketKind.DECIMO -> "Revisa el boleto · Décimo"
                TicketKind.BILLETE -> "Revisa el boleto · Billete"
                TicketKind.PARTICIPACION -> "Revisa el boleto · Participación"
                TicketKind.UNKNOWN -> "Revisa el boleto"
            }
        val notes =
            buildList {
                if (result.numbers.isEmpty()) {
                    add("No hemos encontrado ningún número. Prueba con más luz o escríbelo tú.")
                } else {
                    add("Revisa los números y lo que juegas: la lectura puede fallar.")
                }
                result.donationCents?.let { add("Donativo de ${Money.format(it)}: no se juega, no cuenta.") }
                result.totalPlayedCents?.let {
                    add("Juegas ${Money.format(it)} en total: indica cuánto va a cada número.")
                }
            }
        val rows =
            result.numbers
                .map { ScanRow(it.number, it.amountCents?.let(TicketsUiMapper::amountForForm).orEmpty()) }
                .ifEmpty { listOf(ScanRow("", "")) }
        return ScanReview(id, title, notes, rows)
    }

    const val READ_FAILED = "No se pudo leer la foto. Prueba otra vez o añade el número a mano."
}
