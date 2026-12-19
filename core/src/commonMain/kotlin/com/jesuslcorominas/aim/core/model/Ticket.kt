package com.jesuslcorominas.aim.core.model

/**
 * A number the user plays in the Christmas draw.
 *
 * @property number five digits, zero padded ("00573").
 * @property amountCents what the user plays on it, in cents (a décimo is 2000).
 * @property prizePerDecimoCents accumulated prize of a 20 € décimo with this number in the last check:
 * null while it has never been checked, 0 when it has no prize.
 * @property notifiedPrizeCents prize (for [amountCents]) of the last notification shown, null if none.
 */
data class Ticket(
    val number: String,
    val amountCents: Long,
    val prizePerDecimoCents: Long? = null,
    val notifiedPrizeCents: Long? = null,
) {
    /** Prize for what the user plays, or null while it has never been checked. */
    val prizeCents: Long?
        get() = prizePerDecimoCents?.let { PrizeCalculator.prizeFor(it, amountCents) }
}
