package com.jesuslcorominas.aim.core.model

/**
 * A finished draw as it was archived. It is read-only: nothing edits, checks or notifies its [tickets].
 *
 * @property drawStatus stage of the draw in its last successful check: while it is
 * [DrawStatus.IN_PROGRESS] or earlier, a number without prize may have won one afterwards.
 */
data class PastDraw(
    val year: Int,
    val tickets: List<Ticket>,
    val drawStatus: DrawStatus = DrawStatus.UNKNOWN,
)
