package com.jesuslcorominas.aim.core.util

/** Numbers of the Christmas draw: five digits, 00000 to 99999. */
object TicketNumber {
    private val FIVE_DIGITS = Regex("""^\d{5}$""")

    fun isValid(number: String): Boolean = FIVE_DIGITS.matches(number)

    /** Normalizes a number from a results source ("573", "000573") to five digits, or null if out of range. */
    fun normalize(raw: String): String? {
        val value = raw.trim().toIntOrNull() ?: return null
        if (value !in 0..99_999) return null
        return value.toString().padStart(5, '0')
    }
}
