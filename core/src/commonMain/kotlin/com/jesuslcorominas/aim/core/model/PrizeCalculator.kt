package com.jesuslcorominas.aim.core.model

/** Prices and prize arithmetic of the Christmas draw, in cents to avoid rounding errors. */
object PrizeCalculator {
    /** Price of a décimo, the unit the prizes are published for. */
    const val DECIMO_PRICE_CENTS: Long = 2_000

    /**
     * Prize for [amountCents] played on a number whose 20 € décimo wins [prizePerDecimoCents].
     * Prizes are proportional to the amount played (a 5 € share of a décimo gets a quarter).
     */
    fun prizeFor(
        prizePerDecimoCents: Long,
        amountCents: Long,
    ): Long = prizePerDecimoCents * amountCents / DECIMO_PRICE_CENTS
}
