package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.MainPrizes

/** A place the summary of the main prizes can be read from. */
internal interface MainPrizesSource {
    val name: String

    /**
     * The main prizes of the draw of [drawYear], or null when this source has no summary of that draw.
     *
     * @throws Exception when the summary cannot be read or is not what it documents.
     */
    suspend fun mainPrizes(drawYear: Int): MainPrizes?
}
