package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject

/** Status codes shared by El País and the RTVE mirror. */
internal object ElPaisStatus {
    fun toDrawStatus(code: Int): DrawStatus =
        when (code) {
            0 -> DrawStatus.NOT_STARTED
            1 -> DrawStatus.IN_PROGRESS
            2, 3 -> DrawStatus.PROVISIONAL
            4 -> DrawStatus.OFFICIAL
            else -> DrawStatus.UNKNOWN
        }

    fun hasData(status: DrawStatus) =
        status in setOf(DrawStatus.IN_PROGRESS, DrawStatus.PROVISIONAL, DrawStatus.OFFICIAL)
}

/**
 * El País results API, usually active only around the draw. Answers JavaScript assignments:
 * `?s=1` → `info={"status":S,"error":0}`; `?n=NUMBER` → `busqueda={"numero":N,"premio":E,...,"error":0}`
 * where `premio` is the accumulated prize in euros of a 20 € décimo. One request per number, so it is the
 * last source. It has no year: it is only trusted during December of [drawYear]'s draw, which the caller
 * guarantees by asking for the current draw.
 */
internal class ElPaisSource(
    private val client: HttpClient,
    private val baseUrl: String = BASE_URL,
) : ResultsSource {
    override val name = "El País"

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults? {
        val info = call("$baseUrl?s=1")
        if (info["error"]?.looseLong != 0L) return null
        val status = ElPaisStatus.toDrawStatus(info["status"]?.looseLong?.toInt() ?: return null)
        if (!ElPaisStatus.hasData(status)) return null
        val prizes =
            numbers
                .mapNotNull { number ->
                    val result = call("$baseUrl?n=${number.toInt()}")
                    val euros = result["premio"]?.looseLong ?: return@mapNotNull null
                    if (result["error"]?.looseLong != 0L || euros <= 0) return@mapNotNull null
                    number to euros * 100
                }.toMap()
        return DrawResults(status, prizes)
    }

    private suspend fun call(url: String): JsonObject {
        val response = client.get(url)
        if (!response.status.isSuccess()) {
            throw UnexpectedResponseException(
                name,
                "HTTP ${response.status.value}",
                UnexpectedResponseException.Reason.HttpStatus(response.status.value),
            )
        }
        val body = response.bodyAsText()
        val json = body.substringAfter('=', missingDelimiterValue = "").trim()
        return parseJsonObject(name, json)
    }

    companion object {
        const val BASE_URL = "https://api.elpais.com/ws/LoteriaNavidadPremiados"
    }
}
