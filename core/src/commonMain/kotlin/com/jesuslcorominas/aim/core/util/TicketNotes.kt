package com.jesuslcorominas.aim.core.util

/** The free text the user keeps with a number. */
object TicketNotes {
    const val MAX_LENGTH = 500

    /** The notes as they are stored (without surrounding blanks), or null when they are too long. */
    fun normalize(raw: String): String? = raw.trim().takeIf { it.length <= MAX_LENGTH }
}
