package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.core.model.Ticket
import com.russhwolf.settings.Settings

/** Orders of the list. Ties always go by number, so the order never depends on when a number was added. */
enum class TicketSort(
    val label: String,
    val comparator: Comparator<Ticket>,
) {
    NUMBER("Número", compareBy { it.number }),
    PLAYED("Cantidad jugada", compareByDescending<Ticket> { it.amountCents }.thenBy { it.number }),

    /** Biggest prize first; numbers never checked («Pendiente de comprobar») go last. */
    PRIZE(
        "Premio",
        compareBy<Ticket> { it.prizeCents == null }
            .thenByDescending { it.prizeCents ?: 0 }
            .thenBy { it.number },
    ),
    ;

    companion object {
        /** On the day of the draw, what has won is what matters. */
        val DEFAULT = PRIZE
    }
}

/** The order the user chose for the list, kept on the device like [AddSourceStore]. */
class TicketSortStore(
    private val settings: Settings,
) {
    var selected: TicketSort
        get() =
            settings.getStringOrNull(KEY)?.let { saved -> TicketSort.entries.firstOrNull { it.name == saved } }
                ?: TicketSort.DEFAULT
        set(value) = settings.putString(KEY, value.name)

    private companion object {
        const val KEY = "ticket_sort"
    }
}
