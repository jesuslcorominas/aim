package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.repository.LotteryRepository
import io.ktor.client.HttpClient
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import kotlinx.coroutines.CancellationException
import kotlinx.io.IOException
import kotlin.time.TimeSource

/** Thrown when every source failed: nothing can be said about the draw. */
class NoSourceAvailableException(
    causes: List<Throwable>,
) : IllegalStateException("No results source available: " + causes.joinToString { it.message.orEmpty() })

/**
 * Asks the sources in order (official first) and keeps the first one that has data for the draw. When
 * the ones that answered have no data, the draw has not started; when none answered, it fails.
 *
 * Every source asked and every round leave one line in the system log ([SOURCE_LOG_TAG]). The lines
 * carry only the source, the outcome and fixed reason labels: never numbers, amounts, URLs or bodies.
 * The summary of the main prizes, asked apart, leaves its own `resumen` line.
 */
internal class LotteryRepositoryImpl(
    private val sources: List<ResultsSource>,
    private val log: (String) -> Unit = ::logSourceEvent,
    private val mainPrizesSource: MainPrizesSource? = null,
) : LotteryRepository {
    constructor(client: HttpClient) : this(MirrorSource(client), client)

    private constructor(mirror: MirrorSource, client: HttpClient) : this(
        sources = listOf(SelaeSource(client), mirror, ElPaisSource(client)),
        mainPrizesSource = mirror,
    )

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults {
        val errors = mutableListOf<Throwable>()
        for (source in sources) {
            val start = TimeSource.Monotonic.markNow()
            try {
                val results = source.results(numbers, drawYear)
                val ms = start.elapsedNow().inWholeMilliseconds
                if (results != null) {
                    log("fuente=\"${source.name}\" resultado=datos estado=${results.status} ms=$ms")
                    log("ronda final=\"${source.name}\" estado=${results.status}")
                    return results
                }
                log("fuente=\"${source.name}\" resultado=sin-datos ms=$ms")
            } catch (e: CancellationException) {
                throw e
            } catch (
                @Suppress("TooGenericExceptionCaught") e: Exception,
            ) {
                val ms = start.elapsedNow().inWholeMilliseconds
                log("fuente=\"${source.name}\" resultado=error motivo=${reasonOf(e)} ms=$ms")
                errors += e
            }
        }
        if (errors.size == sources.size) {
            log("ronda final=ninguna error=todas-fallaron")
            throw NoSourceAvailableException(errors)
        }
        log("ronda final=ninguna estado=${DrawStatus.NOT_STARTED}")
        return DrawResults(DrawStatus.NOT_STARTED, emptyMap())
    }

    override suspend fun mainPrizes(drawYear: Int): MainPrizes? {
        val source = mainPrizesSource ?: return null
        val start = TimeSource.Monotonic.markNow()
        try {
            val prizes = source.mainPrizes(drawYear)
            val outcome = if (prizes != null) "datos" else "sin-datos"
            log("resumen fuente=\"${source.name}\" resultado=$outcome ms=${start.elapsedNow().inWholeMilliseconds}")
            return prizes
        } catch (e: CancellationException) {
            throw e
        } catch (
            @Suppress("TooGenericExceptionCaught") e: Exception,
        ) {
            val ms = start.elapsedNow().inWholeMilliseconds
            log("resumen fuente=\"${source.name}\" resultado=error motivo=${reasonOf(e)} ms=$ms")
            throw e
        }
    }

    /** A fixed label for the log: class names are obfuscated in release and messages may carry data. */
    private fun reasonOf(e: Exception): String =
        when (e) {
            is UnexpectedResponseException ->
                when (val reason = e.reason) {
                    is UnexpectedResponseException.Reason.HttpStatus -> "http-${reason.code}"
                    UnexpectedResponseException.Reason.NotJson -> "no-json"
                    UnexpectedResponseException.Reason.UnexpectedShape -> "respuesta-inesperada"
                }
            is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException -> "timeout"
            is IOException -> "red"
            else -> "otro"
        }
}
