package com.jesuslcorominas.aim.core.usecase

import kotlin.time.Duration.Companion.minutes

/** Calendar facts of the Christmas draw. */
object DrawCalendar {
    /** How often the numbers are checked, foreground and background. */
    val CHECK_INTERVAL = 5.minutes

    private const val MILLIS_PER_HOUR = 3_600_000L
    private const val MILLIS_PER_DAY = 86_400_000L

    // 9:00 in Madrid, which is UTC+1 in December (no summer time).
    private const val DRAW_START_UTC_HOUR = 8

    // Automatic checks end at 14:30 in Madrid: the draw usually ends around 14:00.
    private const val AUTO_CHECK_MILLIS = 5 * MILLIS_PER_HOUR + 30 * 60_000L
    private const val DRAW_MONTH = 12
    private const val DRAW_DAY = 22

    // Prizes can be claimed for three months: until 22 March, or the 23rd when the 22nd is a Sunday.
    private const val CYCLE_START_MONTH = 3
    private const val CYCLE_START_DAY = 24
    private const val DAYS_PER_400_YEARS = 146_097L
    private const val JANUARY_FIRST_MONTH_INDEX = 10

    /**
     * Year of the draw whose results matter at [epochMillis]: the draw of 22 December of that year.
     * Until 23 March the previous December still counts; the next draw takes over on 24 March at
     * 00:00, Madrid time.
     */
    fun drawYear(epochMillis: Long): Int {
        // Madrid is UTC+1 on 24 March: summer time never starts before the 25th.
        val (year, month, day) = civilDate((epochMillis + MILLIS_PER_HOUR).floorDiv(MILLIS_PER_DAY))
        val started = month > CYCLE_START_MONTH || (month == CYCLE_START_MONTH && day >= CYCLE_START_DAY)
        return if (started) year else year - 1
    }

    /** Year of the last draw that had begun at [epochMillis]: the only one a successful check can be about. */
    fun lastStartedDrawYear(epochMillis: Long): Int {
        val year = drawYear(epochMillis)
        return if (epochMillis < drawStartEpochMillis(year)) year - 1 else year
    }

    /** Start of the draw of [year]: 22 December at 9:00, Madrid time. No result exists before it. */
    fun drawStartEpochMillis(year: Int): Long =
        daysSinceEpoch(year, DRAW_MONTH, DRAW_DAY) * MILLIS_PER_DAY + DRAW_START_UTC_HOUR * MILLIS_PER_HOUR

    /** End of the automatic checks of the draw of [year]: 22 December at 14:30, Madrid time. */
    fun autoCheckEndEpochMillis(year: Int): Long = drawStartEpochMillis(year) + AUTO_CHECK_MILLIS

    /**
     * Whether the automatic checks of the draw that matters at [epochMillis] are over. From then on
     * only the user asks for results, until the next draw comes up on 24 March.
     */
    fun isAutoCheckOver(epochMillis: Long): Boolean = epochMillis >= autoCheckEndEpochMillis(drawYear(epochMillis))

    /** Start of the draw still to come at [epochMillis], or null once the draw that matters has begun. */
    fun upcomingDrawStart(epochMillis: Long): Long? =
        drawStartEpochMillis(drawYear(epochMillis)).takeIf { epochMillis < it }

    // Days since 1970-01-01 of a civil date (Howard Hinnant's algorithm, inverse of civilDate).
    private fun daysSinceEpoch(
        year: Int,
        month: Int,
        day: Int,
    ): Long {
        val y = (if (month <= 2) year - 1 else year).toLong()
        val era = y.floorDiv(400L)
        val yoe = y - era * 400
        val mp = if (month > 2) month - 3 else month + 9
        val doy = (153L * mp + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * DAYS_PER_400_YEARS + doe - 719_468
    }

    // Civil date from days since 1970-01-01 (Howard Hinnant's algorithm), to keep core free of kotlinx-datetime.
    private fun civilDate(daysSinceEpoch: Long): Triple<Int, Int, Int> {
        val z = daysSinceEpoch + 719_468
        val era = z.floorDiv(DAYS_PER_400_YEARS)
        val doe = z - era * DAYS_PER_400_YEARS
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val day = doy - (153 * mp + 2) / 5 + 1
        val month = if (mp < JANUARY_FIRST_MONTH_INDEX) mp + 3 else mp - 9
        val year = yoe + era * 400 + if (month <= 2) 1 else 0
        return Triple(year.toInt(), month.toInt(), day.toInt())
    }
}
