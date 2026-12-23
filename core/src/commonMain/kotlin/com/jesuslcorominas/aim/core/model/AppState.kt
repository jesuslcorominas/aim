package com.jesuslcorominas.aim.core.model

/** Everything the app keeps between launches. */
data class AppState(
    val tickets: List<Ticket> = emptyList(),
    val drawStatus: DrawStatus = DrawStatus.UNKNOWN,
    /** Epoch milliseconds of the last successful check, null if none. */
    val lastCheckEpochMillis: Long? = null,
    /** Whether the last check failed (no source answered). */
    val lastCheckFailed: Boolean = false,
    /** Year of the draw [tickets] belong to. Null when unknown: version 1.0.2 and earlier did not store it. */
    val drawYear: Int? = null,
    /** The draws of previous years, one per year. */
    val history: List<PastDraw> = emptyList(),
    /** The main prizes of the draw of [drawYear] as last read, null if never read. Not kept in [history]. */
    val mainPrizes: MainPrizes? = null,
)
