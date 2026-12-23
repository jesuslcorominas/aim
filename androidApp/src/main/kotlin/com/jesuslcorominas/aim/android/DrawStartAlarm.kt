package com.jesuslcorominas.aim.android

import kotlin.math.ceil

/**
 * Timing of the 9:00 alarm when exact alarms are not allowed.
 *
 * `AlarmManager.setAndAllowWhileIdle` is inexact: Android gives it a window of 0.75 times how far
 * ahead it is set, capped at one hour, and with the device asleep delivers it at the end of that
 * window (measured on API 36, see docs/segundo-plano.md). So the trigger is placed where the window
 * ends at the start of the draw; if it arrives earlier, the receiver arms it again.
 */
object DrawStartAlarm {
    /** Fraction of the time ahead that AlarmManager adds as window to an inexact alarm. */
    private const val WINDOW_FACTOR = 0.75

    /** AlarmManager caps the window of a one-off inexact alarm at one hour. */
    private const val MAX_WINDOW_MILLIS = 3_600_000L

    /** Below this time ahead AlarmManager gives no window (its min_futurity). */
    private const val MIN_FUTURITY_MILLIS = 5_000L

    /** With less than this left the alarm goes at the start itself: its window stays under 4.5 minutes. */
    private const val SHORT_LEAD_MILLIS = 6 * 60_000L

    /** When to set the alarm at [now] so that its window ends at [start]. */
    fun inexactTrigger(
        now: Long,
        start: Long,
    ): Long {
        val left = start - now
        if (left <= SHORT_LEAD_MILLIS) return start
        // trigger + 0.75 * (trigger - now) = start; rounded up so the window does not end before it.
        val ahead = ceil(left / (1 + WINDOW_FACTOR)).toLong() + 1
        return maxOf(now + ahead, start - MAX_WINDOW_MILLIS)
    }

    /** The window AlarmManager gives an inexact one-off alarm set [futurity] milliseconds ahead. */
    fun systemWindow(futurity: Long): Long =
        if (futurity < MIN_FUTURITY_MILLIS) 0 else minOf((WINDOW_FACTOR * futurity).toLong(), MAX_WINDOW_MILLIS)

    /** The "draw starts" notice goes out once per draw: not again if it already went out for [year]. */
    fun shouldNotify(
        notifiedYear: Int?,
        year: Int,
    ): Boolean = notifiedYear != year
}
