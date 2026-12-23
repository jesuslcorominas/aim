package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.runtime.Composable

/** Shares a number of the list through the system share sheet. */
interface TicketSharer {
    /** False where sharing is not offered (iOS for now): the button is not drawn. */
    val canShare: Boolean

    /** Sends the number, what is played and its photo if it has one; never the prize nor the notes. */
    fun share(item: TicketItem)
}

@Composable
expect fun rememberTicketSharer(): TicketSharer
