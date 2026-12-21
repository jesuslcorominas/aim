package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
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
 */
internal class MirrorSource(
    private val client: HttpClient,
    private val baseUrl: String = BASE_URL,
) : ResultsSource {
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
    }
}
