package com.jesuslcorominas.aim.ui

import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.util.Money

/** Texts of a prize notification, shared by the platform notifiers. */
object NotificationText {
    fun title(prize: PrizeNotification) = "¡El ${prize.number} tiene premio!"

    fun body(prize: PrizeNotification) =
        "Por tus ${Money.format(prize.amountCents)} te tocan ${Money.format(prize.prizeCents)}."
}
