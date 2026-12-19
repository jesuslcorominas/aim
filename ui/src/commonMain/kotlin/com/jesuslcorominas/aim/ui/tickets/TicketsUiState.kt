package com.jesuslcorominas.aim.ui.tickets

/** What the list screen shows. Texts are already formatted. */
data class TicketsUiState(
    val items: List<TicketItem> = emptyList(),
    val totalPlayed: String = "0 €",
    val totalWon: String = "0 €",
    val status: String = "",
    val live: Boolean = false,
    val checking: Boolean = false,
    val form: TicketForm? = null,
    val pendingDelete: String? = null,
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
