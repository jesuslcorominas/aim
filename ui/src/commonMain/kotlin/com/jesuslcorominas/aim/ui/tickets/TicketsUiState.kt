package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.ui.scan.ScanReview

/** What the list screen shows. Texts are already formatted. */
data class TicketsUiState(
    val items: List<TicketItem> = emptyList(),
    /** What each number of the list plays, in cents: to warn when the same number is added again. */
    val playedByNumber: Map<String, Long> = emptyMap(),
    val totalPlayed: String = "0 €",
    val totalWon: String = "0 €",
    val status: String = "",
    val live: Boolean = false,
    val checking: Boolean = false,
    val form: TicketForm? = null,
    /** The way of adding the user chose to keep, or null to be asked every time. */
    val addSource: AddSource? = null,
    /** How the list is ordered; [items] already come in this order. */
    val sort: TicketSort = TicketSort.DEFAULT,
    val pendingDelete: String? = null,
    /** Reading the text of a photo. */
    val scanning: Boolean = false,
    val scanReview: ScanReview? = null,
    /** A one-off message (a photo that could not be read). */
    val message: String? = null,
)

data class TicketItem(
    val number: String,
    val played: String,
    val prize: String,
    val won: Boolean,
)

/** The add or edit sheet. [originalNumber] is null when adding. */
data class TicketForm(
    val originalNumber: String? = null,
    val number: String = "",
    val amount: String = "20",
    val error: String? = null,
)
