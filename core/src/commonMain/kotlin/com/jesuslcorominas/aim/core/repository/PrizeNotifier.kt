package com.jesuslcorominas.aim.core.repository

import com.jesuslcorominas.aim.core.model.PrizeNotification

/** Shows a local notification for each prize. Implemented per platform. */
fun interface PrizeNotifier {
    fun notify(prizes: List<PrizeNotification>)
}
