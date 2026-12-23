package com.jesuslcorominas.aim.core.model

/**
 * A number the user plays in the Christmas draw.
 *
 * @property number five digits, zero padded ("00573").
 * @property amountCents what the user plays on it, in cents (a décimo is 2000).
 * @property prizePerDecimoCents accumulated prize of a 20 € décimo with this number in the last check:
 * null while it has never been checked, 0 when it has no prize.
 * @property notifiedPrizeCents prize (for [amountCents]) of the last notification shown, null if none.
 * @property photo name of the file of its photo, kept by the app; several numbers read from the same
 * photo share it. Null when it has none.
 * @property notes free text of the user, empty when there is none.
 */
data class Ticket(
    val number: String,
    val amountCents: Long,
    val prizePerDecimoCents: Long? = null,
    val notifiedPrizeCents: Long? = null,
    val photo: String? = null,
    val notes: String = "",
) {
    /** Prize for what the user plays, or null while it has never been checked. */
    val prizeCents: Long?
        get() = prizePerDecimoCents?.let { PrizeCalculator.prizeFor(it, amountCents) }
}
