package com.jesuslcorominas.aim.data.remote

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.PrizeCalculator
import com.jesuslcorominas.aim.core.util.TicketNumber
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive

/**
 * Official results of SELAE (loteriasyapuestas.es), the organiser of the draw.
 *
 * - `estadoCelebracionLNAC.json` gives the draw id of the next Christmas draw (`drawIdNavidad`) and
 *   whether a draw is being held now (`estadoCelebracionLNAC`).
 * - `premioDecimoWeb?idsorteo=` gives every number with a prize: `compruebe[].decimo` (six digits) and
 *   `compruebe[].prize`, the accumulated prize in cents of a décimo of `importePorDefecto` cents. Before
 *   there is data it answers the JSON string "E019".
 *
 * The site is behind bot protection that may refuse the app (HTTP 403); then the next source is used.
 */
internal class SelaeSource(
    private val client: HttpClient,
    private val baseUrl: String = BASE_URL,
) : ResultsSource {
    override val name = "SELAE"

    override suspend fun results(
        numbers: Set<String>,
        drawYear: Int,
    ): DrawResults? {
        val state = parseJsonObject(name, fetch("$baseUrl/f/loterias/estaticos/json/estadoCelebracionLNAC.json"))
        val draw =
            state["sorteoEnCelebracionLNAC"] as? JsonObject
                ?: throw UnexpectedResponseException(name, "no sorteoEnCelebracionLNAC")
        val year = draw["anyo"]?.looseLong?.toInt()
        val drawId = draw["drawIdNavidad"]?.looseLong ?: throw UnexpectedResponseException(name, "no drawIdNavidad")
        val inProgress = (state["estadoCelebracionLNAC"] as? JsonPrimitive)?.booleanOrNull == true
        // drawIdNavidad is the Christmas draw of the year SELAE is on; another year means no data for ours.
        if (year != null && year != drawYear) return null

        val list = parseJson(name, fetch("$baseUrl/servicios/premioDecimoWeb?idsorteo=$drawId"))
        if (list !is JsonObject) return null // "E019": no results yet.
        val compruebe = list["compruebe"]?.jsonArray ?: return null
        val defaultPriceCents =
            list["importePorDefecto"]?.looseLong?.takeIf { it > 0 } ?: PrizeCalculator.DECIMO_PRICE_CENTS
        val prizes =
            compruebe
                .asSequence()
                .mapNotNull { entry ->
                    val obj = entry as? JsonObject ?: return@mapNotNull null
                    val number = obj["decimo"]?.jsonPrimitive?.content?.let(TicketNumber::normalize)
                    val prize = obj["prize"]?.looseLong
                    if (number == null || prize == null || number !in numbers) return@mapNotNull null
                    number to prize * PrizeCalculator.DECIMO_PRICE_CENTS / defaultPriceCents
                }.toMap()
        val official = list["urlListadoOficial"]?.jsonPrimitive?.content?.isNotBlank() == true
        val status =
            when {
                inProgress -> DrawStatus.IN_PROGRESS
                official -> DrawStatus.OFFICIAL
                else -> DrawStatus.PROVISIONAL
            }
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
        const val BASE_URL = "https://www.loteriasyapuestas.es"
    }
}
