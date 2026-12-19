package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults

/** One place the results can be read from. */
internal interface ResultsSource {
    val name: String

    /**
     * Results for [numbers] in the draw of [drawYear], or null when this source has no data for that
     * draw yet (not started, or still holding last year's list).
     *
     * @throws Exception when the source cannot be read (blocked, down, unexpected answer).
     */
    suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults?
}
