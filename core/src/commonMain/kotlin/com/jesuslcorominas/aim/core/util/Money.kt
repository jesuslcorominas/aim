package com.jesuslcorominas.aim.core.util

/** Euro amounts in Spanish format, done by hand because common code has no locale formatting. */
object Money {
    /** Largest amount accepted for one number: 100 billetes. */
    const val MAX_AMOUNT_CENTS: Long = 2_000_000

    /** "1.250 €", "2,50 €", "0 €". */
    fun format(cents: Long): String {
        val negative = cents < 0
        val abs = if (negative) -cents else cents
        val euros = abs / 100
        val rest = abs % 100
        val grouped =
            euros
                .toString()
                .reversed()
                .chunked(3)
                .joinToString(".")
                .reversed()
        val decimals = if (rest == 0L) "" else "," + rest.toString().padStart(2, '0')
        return (if (negative) "-" else "") + grouped + decimals + " €"
    }

    /**
     * Parses what the user types ("20", "2,5", "2.50", "1.000") into cents, or null if it is not a valid
     * positive amount of at most two decimals and [MAX_AMOUNT_CENTS].
     */
    fun parse(text: String): Long? {
        val clean = text.trim().removeSuffix("€").trim()
        if (clean.isEmpty()) return null
        // A dot followed by exactly three digits is a thousands separator ("1.000"); otherwise a decimal one.
        val normalized =
            if (Regex("""^\d{1,3}(\.\d{3})+$""").matches(clean)) {
                clean.replace(".", "")
            } else {
                clean.replace(',', '.')
            }
        val match = Regex("""^(\d+)(?:\.(\d{1,2}))?$""").matchEntire(normalized) ?: return null
        val euros = match.groupValues[1].toLongOrNull() ?: return null
        val decimals = match.groupValues[2].padEnd(2, '0').toLong()
        if (euros > MAX_AMOUNT_CENTS / 100) return null
        val cents = euros * 100 + decimals
        return cents.takeIf { it in 1..MAX_AMOUNT_CENTS }
    }
}
