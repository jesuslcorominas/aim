package com.jesuslcorominas.aim.core.model

/** Everything the app keeps between launches. */
data class AppState(
    val tickets: List<Ticket> = emptyList(),
    val drawStatus: DrawStatus = DrawStatus.UNKNOWN,
    /** Epoch milliseconds of the last successful check, null if none. */
    val lastCheckEpochMillis: Long? = null,
    /** Whether the last check failed (no source answered). */
    val lastCheckFailed: Boolean = false,
)
