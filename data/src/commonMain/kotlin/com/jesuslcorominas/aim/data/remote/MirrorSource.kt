package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.util.TicketNumber
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess

/**
 * Community mirror of the results published by RTVE during the draw (api-loteria.pabloclementeperez.com).
 * Unofficial and a few minutes behind, but open and without bot protection.
 *
 * - `LoteriaNavidadCurrentStatus.json`: `year` and `status` (0 not started, 1 in progress,
 *   2 provisional, 3 semi-official, 4 official).
 * - `LoteriaNavidad.json`: number (no padding) → accumulated prize in euros of a 200 € billete, as strings,
 *   plus a `status` key. It keeps last year's list until the new draw starts, so `year` is checked first.
 * - `LoteriaNavidadResumen.json`: `year`, `error` and `numero1` to `numero13`, the main prizes in the
 *   order of [MainPrizes.CATEGORIES], as numbers without padding; `-1` for one not drawn yet.
 */
internal class MirrorSource(
    private val client: HttpClient,
    private val baseUrl: String = BASE_URL,
) : ResultsSource,
    MainPrizesSource {
    override val name = "RTVE mirror"

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults? {
        val current = parseJsonObject(name, fetch("$baseUrl/LoteriaNavidadCurrentStatus.json"))
        val year = current["year"]?.looseLong?.toInt()
        val status = current["status"]?.looseLong?.toInt()?.let(ElPaisStatus::toDrawStatus)
        if (year != drawYear || status == null || !ElPaisStatus.hasData(status)) return null

        val list = parseJsonObject(name, fetch("$baseUrl/LoteriaNavidad.json"))
        val prizes =
            list
                .asSequence()
                .mapNotNull { (key, value) ->
                    val number = TicketNumber.normalize(key) ?: return@mapNotNull null
                    if (number !in numbers) return@mapNotNull null
                    // Euros per billete of 10 décimos → cents per décimo.
                    val eurosPerBillete = value.looseLong ?: return@mapNotNull null
                    number to eurosPerBillete * CENTS_PER_EURO / DECIMOS_PER_BILLETE
                }.toMap()
        return DrawResults(status, prizes)
    }

    override suspend fun mainPrizes(drawYear: Int): MainPrizes? {
        val summary = parseJsonObject(name, fetch("$baseUrl/LoteriaNavidadResumen.json"))
        val year = summary["year"]?.looseLong?.toInt()
        val error = summary["error"]?.looseLong ?: 0
        if (year != drawYear || error != 0L) return null
        val numbers =
            (1..MainPrizes.COUNT).map { position ->
                val value =
                    summary["numero$position"]?.looseLong
                        ?: throw UnexpectedResponseException(name, "summary numero$position missing or not a number")
                if (value == NOT_DRAWN) {
                    null
                } else {
                    TicketNumber.normalize(value.toString())
                        ?: throw UnexpectedResponseException(name, "summary numero$position out of range")
                }
            }
        return MainPrizes(drawYear, numbers)
    }

    private suspend fun fetch(url: String): String {
        val response = client.get(url)
        if (!response.status.isSuccess()) {
            throw UnexpectedResponseException(
                name,
                "HTTP ${response.status.value}",
                UnexpectedResponseException.Reason.HttpStatus(response.status.value),
            )
        }
        return response.bodyAsText()
    }

    companion object {
        const val BASE_URL = "https://api-loteria.pabloclementeperez.com/output"
        private const val CENTS_PER_EURO = 100L
        private const val DECIMOS_PER_BILLETE = 10L
        private const val NOT_DRAWN = -1L
    }
}
