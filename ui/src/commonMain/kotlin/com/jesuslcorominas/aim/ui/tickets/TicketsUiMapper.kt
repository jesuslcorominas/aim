package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizeCategory
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.PrizeCalculator
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.DrawCalendar
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.core.util.TicketNotes

/** Turns the domain state into the texts of the screen (Spanish only for now). */
object TicketsUiMapper {
    private const val MILLIS_PER_MINUTE = 60_000L
    private const val MINUTES_PER_HOUR = 60L
    private const val MINUTES_PER_DAY = 1_440L
    private val FINISHED = setOf(DrawStatus.PROVISIONAL, DrawStatus.OFFICIAL)

    fun map(
        state: AppState,
        nowEpochMillis: Long,
        sort: TicketSort = TicketSort.DEFAULT,
        photoExists: (String) -> Boolean = { true },
    ): TicketsUiState {
        // A previous draw is shown in the history, even before the first check archives it.
        val current = state.forDrawAt(nowEpochMillis)
        return TicketsUiState(
            items =
                current.tickets.sortedWith(sort.comparator).map { ticket ->
                    // A restored backup brings the numbers without their photos: those show as without one.
                    item(
                        ticket,
                        current.drawStatus,
                    ).copy(photo = ticket.photo?.takeIf(photoExists), notes = ticket.notes)
                },
            playedByNumber = current.tickets.associate { it.number to it.amountCents },
            totalPlayed = Money.format(current.tickets.sumOf { it.amountCents }),
            totalWon = Money.format(current.tickets.sumOf { it.prizeCents ?: 0 }),
            status = status(current, nowEpochMillis),
            live = current.drawStatus == DrawStatus.IN_PROGRESS,
            history = current.history.sortedByDescending { it.year }.map { pastDraw(it, sort) },
            mainPrizes = mainPrizes(current, nowEpochMillis),
        )
    }

    /** The main prizes of the draw of [nowEpochMillis], or null when there is no summary of it. */
    private fun mainPrizes(
        current: AppState,
        nowEpochMillis: Long,
    ): MainPrizesPanel? {
        val prizes = current.mainPrizes?.takeIf { it.year == DrawCalendar.drawYear(nowEpochMillis) } ?: return null
        val own = current.tickets.map { it.number }.toSet()
        val drawn = MainPrizes.CATEGORIES.zip(prizes.numbers).groupBy({ it.first }, { it.second })

        fun group(
            category: MainPrizeCategory,
            title: String,
            single: String = title,
        ): MainPrizeGroup {
            val prize = "${Money.format(category.prizePerDecimoCents)} al décimo"
            return MainPrizeGroup(
                title = title,
                prize = prize,
                numbers =
                    drawn.getValue(category).sortedWith(nullsLast(naturalOrder())).map {
                        mainPrizeNumber(it, single, prize, owned = it in own)
                    },
            )
        }
        return MainPrizesPanel(
            year = prizes.year,
            first = group(MainPrizeCategory.FIRST, "El Gordo"),
            second = group(MainPrizeCategory.SECOND, "Segundo premio"),
            third = group(MainPrizeCategory.THIRD, "Tercer premio"),
            fourth = group(MainPrizeCategory.FOURTH, "Cuartos premios", single = "Cuarto premio"),
            fifth = group(MainPrizeCategory.FIFTH, "Quintos premios", single = "Quinto premio"),
        )
    }

    private fun mainPrizeNumber(
        number: String?,
        title: String,
        prize: String,
        owned: Boolean,
    ) = MainPrizeNumber(
        number = number ?: "-----",
        pending = number == null,
        owned = owned,
        description =
            listOfNotNull(title, number ?: "Pendiente", prize, "Lo juegas".takeIf { owned }).joinToString(", "),
    )

    private fun pastDraw(
        draw: PastDraw,
        sort: TicketSort,
    ): PastDrawItem {
        val finished = draw.drawStatus in FINISHED
        return PastDrawItem(
            year = draw.year,
            items =
                draw.tickets.sortedWith(sort.comparator).map {
                    val item = item(it, draw.drawStatus)
                    when (it.prizeCents) {
                        null -> item.copy(prize = "Sin comprobar")
                        0L -> item.copy(prize = if (finished) "Sin premio" else "Sin premio en la última comprobación")
                        else -> item
                    }
                },
            totalPlayed = Money.format(draw.tickets.sumOf { it.amountCents }),
            totalWon = Money.format(draw.tickets.sumOf { it.prizeCents ?: 0 }),
            note =
                "La última comprobación fue antes de que terminara el sorteo: pueden faltar premios."
                    .takeIf { !finished && draw.tickets.any { it.prizeCents != null } },
        )
    }

    fun item(
        ticket: Ticket,
        drawStatus: DrawStatus,
    ): TicketItem {
        val prize = ticket.prizeCents
        val text =
            when {
                prize == null -> "Pendiente de comprobar"
                prize > 0 && ticket.prizePerDecimoCents == PrizeCalculator.DECIMO_PRICE_CENTS ->
                    "Reintegro · ${Money.format(prize)}"
                prize > 0 -> "¡Premio! ${Money.format(prize)}"
                drawStatus in FINISHED -> "Sin premio"
                else -> "Sin premio por ahora"
            }
        return TicketItem(ticket.number, Money.format(ticket.amountCents), text, won = (prize ?: 0) > 0)
    }

    fun status(
        state: AppState,
        nowEpochMillis: Long,
    ): String {
        DrawCalendar.upcomingDrawStart(nowEpochMillis)?.let { return beforeDraw(it - nowEpochMillis) }
        val draw =
            when (state.drawStatus) {
                DrawStatus.UNKNOWN -> "Aún sin comprobar"
                DrawStatus.NOT_STARTED -> "El sorteo no ha empezado"
                DrawStatus.IN_PROGRESS -> "Sorteo en curso"
                DrawStatus.PROVISIONAL -> "Sorteo terminado · lista provisional"
                DrawStatus.OFFICIAL -> "Lista oficial de premios"
            }
        val last = state.lastCheckEpochMillis
        val check =
            when {
                state.lastCheckFailed -> "no se pudo comprobar, se reintentará"
                last == null -> null
                else -> {
                    val minutes = ((nowEpochMillis - last) / MILLIS_PER_MINUTE).coerceAtLeast(0)
                    if (minutes == 0L) "comprobado ahora" else "comprobado hace $minutes min"
                }
            }
        return listOfNotNull(draw, check).joinToString(" · ")
    }

    private fun beforeDraw(remainingMillis: Long): String {
        val minutes = (remainingMillis + MILLIS_PER_MINUTE - 1) / MILLIS_PER_MINUTE
        val days = minutes / MINUTES_PER_DAY
        val hours = minutes % MINUTES_PER_DAY / MINUTES_PER_HOUR
        val left =
            when {
                days > 1 -> "faltan $days días"
                days == 1L && hours > 0 -> "falta 1 día y $hours h"
                days == 1L -> "falta 1 día"
                hours > 0 -> "faltan $hours h ${minutes % MINUTES_PER_HOUR} min"
                else -> "faltan $minutes min"
            }
        return "El sorteo empieza el 22 de diciembre a las 9:00 · $left"
    }

    fun error(error: TicketError): String =
        when (error) {
            TicketError.INVALID_NUMBER -> "El número debe tener 5 cifras"
            TicketError.INVALID_AMOUNT -> "Introduce una cantidad entre 0,01 y 20.000 €"
            TicketError.DUPLICATED_NUMBER -> "Ese número ya está en la lista"
            TicketError.NOT_FOUND -> "Ese número ya no está en la lista"
            TicketError.NOTES_TOO_LONG -> "Las notas no pueden pasar de ${TicketNotes.MAX_LENGTH} caracteres"
        }

    // What the back of a ticket says to a screen reader.
    fun photoDescription(number: String) = "Foto del $number. Toca para verla a pantalla completa"

    const val NO_PHOTO = "Sin imagen"

    fun takePhotoDescription(number: String) = "Hacer una foto del $number"

    fun photoOptionsDescription(number: String) = "Opciones de la foto del $number"

    fun notesDescription(notes: String) = if (notes.isBlank()) "Sin notas. Toca para añadir" else "Notas: $notes"

    fun removePhotoTitle(number: String) = "¿Quitar la foto del $number?"

    const val PHOTO_NOT_SAVED = "No se pudo guardar la foto. Prueba otra vez."

    /**
     * What sharing a number sends: the number and what is played ([played], as the list shows it), and a
     * link to the app on Google Play. Never the prize nor the notes, which are private.
     */
    fun shareText(
        number: String,
        played: String,
        appId: String,
    ) = "Juego el $number ($played) en el Sorteo de Navidad\nCon ¿Ya soy millonario?: ${playStoreUrl(appId)}"

    fun playStoreUrl(appId: String) = "https://play.google.com/store/apps/details?id=$appId"

    /** The share button, and the title of the system share sheet. */
    fun shareDescription(number: String) = "Compartir $number"

    /** Amount of a ticket as the form shows it ("20", "2,50"). */
    fun amountForForm(cents: Long): String = Money.format(cents).removeSuffix(" €").replace(".", "")
}
