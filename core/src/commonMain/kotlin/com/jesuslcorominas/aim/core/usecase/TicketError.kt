package com.jesuslcorominas.aim.core.usecase

/** Why a ticket could not be saved. */
enum class TicketError {
    INVALID_NUMBER,
    INVALID_AMOUNT,

    /** Editing a ticket to a number that another ticket already has. */
    DUPLICATED_NUMBER,

    /** The ticket being edited or deleted no longer exists. */
    NOT_FOUND,

    /** The notes are longer than [com.jesuslcorominas.aim.core.util.TicketNotes.MAX_LENGTH]. */
    NOTES_TOO_LONG,
}

/** Result of saving a ticket: null on success, otherwise the error. */
typealias TicketResult = TicketError?
