package com.jesuslcorominas.aim.core.util

/** The free text the user keeps with a number. */
object TicketNotes {
    const val MAX_LENGTH = 500

    /** [raw] cut to [MAX_LENGTH], never through the middle of a character made of two (an emoji). */
    fun clip(raw: String): String {
        if (raw.length <= MAX_LENGTH) return raw
        val end = if (raw[MAX_LENGTH - 1].isHighSurrogate()) MAX_LENGTH - 1 else MAX_LENGTH
        return raw.substring(0, end)
    }

    /** The notes as they are stored (without surrounding blanks), or null when they are too long. */
    fun normalize(raw: String): String? = raw.trim().takeIf { it.length <= MAX_LENGTH }
}
