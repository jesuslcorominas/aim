package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.runtime.Composable

// Sharing is not offered here: the back of a ticket has no share button.
private object NoTicketSharer : TicketSharer {
    override val canShare = false

    override fun share(item: TicketItem) = Unit
}

@Composable
actual fun rememberTicketSharer(): TicketSharer = NoTicketSharer
