package com.jesuslcorominas.aim.core.repository

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.MainPrizes

/** Source of the results of the Christmas draw. */
interface LotteryRepository {
    /**
     * Results for [numbers] (five digits each) in the draw of [drawYear].
     *
     * @throws Exception when no source could be read.
     */
    suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults

    /**
     * The main prizes of the draw of [drawYear], or null when there is no summary of that draw yet.
     *
     * @throws Exception when the summary could not be read.
     */
    suspend fun mainPrizes(drawYear: Int): MainPrizes?
}
