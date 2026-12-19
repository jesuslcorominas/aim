package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.repository.LotteryRepository
import io.ktor.client.HttpClient
import kotlinx.coroutines.CancellationException

/** Thrown when every source failed: nothing can be said about the draw. */
class NoSourceAvailableException(
    causes: List<Throwable>,
) : IllegalStateException("No results source available: " + causes.joinToString { it.message.orEmpty() })

/**
 * Asks the sources in order (official first) and keeps the first one that has data for the draw. When
 * the ones that answered have no data, the draw has not started; when none answered, it fails.
 */
internal class LotteryRepositoryImpl(
    private val sources: List<ResultsSource>,
) : LotteryRepository {
    constructor(client: HttpClient) : this(listOf(SelaeSource(client), MirrorSource(client), ElPaisSource(client)))

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults {
        val errors = mutableListOf<Throwable>()
        for (source in sources) {
            try {
                source.results(numbers, drawYear)?.let { return it }
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                errors += e
            }
        }
        if (errors.size == sources.size) throw NoSourceAvailableException(errors)
        return DrawResults(DrawStatus.NOT_STARTED, emptyMap())
    }
}
