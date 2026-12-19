package com.jesuslcorominas.aim.core.usecase

import kotlin.time.Duration.Companion.minutes

/** Calendar facts of the Christmas draw. */
object DrawCalendar {
    /** How often the numbers are checked, foreground and background. */
    val CHECK_INTERVAL = 5.minutes

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val DAYS_PER_400_YEARS = 146_097L
    private const val JANUARY_FIRST_MONTH_INDEX = 10

    /**
     * Year of the draw whose results matter at [epochMillis] (UTC): the draw of 22 December of that
     * year. Until the end of June the results of the previous December still count.
     */
    fun drawYear(epochMillis: Long): Int {
        val (year, month) = yearAndMonth(epochMillis.floorDiv(MILLIS_PER_DAY))
        return if (month <= 6) year - 1 else year
    }

    // Civil date from days since 1970-01-01 (Howard Hinnant's algorithm), to keep core free of kotlinx-datetime.
    private fun yearAndMonth(daysSinceEpoch: Long): Pair<Int, Int> {
        val z = daysSinceEpoch + 719_468
        val era = z.floorDiv(DAYS_PER_400_YEARS)
        val doe = z - era * DAYS_PER_400_YEARS
        val yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val month = if (mp < JANUARY_FIRST_MONTH_INDEX) mp + 3 else mp - 9
        val year = yoe + era * 400 + if (month <= 2) 1 else 0
        return year.toInt() to month.toInt()
    }
}
