package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.core.util.Money
import com.jesuslcorominas.aim.core.util.TicketNumber

/**
 * Warns, while the user types, that a number is already there. It never blocks: adding a number that is
 * in the list adds the amount to it, which is right for a second papeleta of the same number and wrong for
 * the same papeleta typed twice; the user decides.
 */
object DuplicateHint {
    /**
     * Hint for adding [number] with [amount]. [played] is what each number of the list plays, in cents;
     * [earlier] are the amounts typed for the same ticket above this row (a scanned papeleta), as typed.
     */
    fun forAdd(
        number: String,
        amount: String,
        played: Map<String, Long>,
        earlier: List<Pair<String, String>> = emptyList(),
    ): String? {
        if (!TicketNumber.isValid(number)) return null
        val inList = played[number]
        val above = earlier.filter { it.first == number }
        if (inList == null && above.isEmpty()) return null
        val adding = Money.parse(amount)
        val aboveCents = above.sumOf { Money.parse(it.second) ?: 0 }
        if (inList == null) return "El $number ya está más arriba: se sumarán los dos importes."
        val listed = "Ya tienes el $number con ${Money.format(inList)}"
        return when {
            adding != null && above.isNotEmpty() ->
                "$listed y también está más arriba: se sumará todo y quedará en " +
                    "${Money.format(inList + aboveCents + adding)}."
            adding != null ->
                "$listed: se sumarán ${Money.format(adding)} y quedará en ${Money.format(inList + adding)}."
            else -> "$listed: lo que pongas se sumará."
        }
    }

    /** Hint for changing a ticket from [original] to [number]: another ticket already has it, so it cannot be saved. */
    fun forEdit(
        original: String,
        number: String,
        played: Map<String, Long>,
    ): String? =
        "Ya tienes el $number en la lista: edita ese o elige otro número."
            .takeIf { number != original && TicketNumber.isValid(number) && number in played }
}
