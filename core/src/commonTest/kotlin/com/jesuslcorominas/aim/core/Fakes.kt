package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.repository.LotteryRepository
import com.jesuslcorominas.aim.core.repository.PrizeNotifier
import com.jesuslcorominas.aim.core.repository.TicketRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class FakeTicketRepository(
    initial: AppState = AppState(),
) : TicketRepository {
    override val state: StateFlow<AppState>
        get() = flow
    private val flow = MutableStateFlow(initial)
    var updates = 0
        private set

    /** Another write that lands right before the next [update]. */
    var writeInBetween: ((AppState) -> AppState)? = null

    override suspend fun current(): AppState = flow.value

    override suspend fun update(transform: (AppState) -> AppState): AppState {
        updates++
        writeInBetween?.let { flow.value = it(flow.value) }
        writeInBetween = null
        flow.value = transform(flow.value)
        return flow.value
    }
}

class FakeLotteryRepository(
    var results: DrawResults? = null,
    var error: Exception? = null,
) : LotteryRepository {
    val requests = mutableListOf<Pair<Set<String>, Int>>()

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults {
        requests += numbers to drawYear
        error?.let { throw it }
        return results ?: error("No results configured")
    }

    var mainPrizes: MainPrizes? = null
    var mainPrizesError: Exception? = null
    val mainPrizesRequests = mutableListOf<Int>()

    override suspend fun mainPrizes(drawYear: Int): MainPrizes? {
        mainPrizesRequests += drawYear
        mainPrizesError?.let { throw it }
        return mainPrizes
    }
}

class RecordingNotifier : PrizeNotifier {
    val notified = mutableListOf<List<PrizeNotification>>()

    override fun notify(prizes: List<PrizeNotification>) {
        notified += prizes
    }
}
