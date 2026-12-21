package com.jesuslcorominas.aim.core.repository

import com.jesuslcorominas.aim.core.model.DrawResults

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
}
