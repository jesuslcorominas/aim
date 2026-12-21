package com.jesuslcorominas.aim.core.model

/** A prize the user has to be told about. */
data class PrizeNotification(
    val number: String,
    val amountCents: Long,
    val prizeCents: Long,
)
