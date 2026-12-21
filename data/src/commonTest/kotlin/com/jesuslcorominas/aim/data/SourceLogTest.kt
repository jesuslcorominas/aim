package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.data.remote.LotteryRepositoryImpl
import com.jesuslcorominas.aim.data.remote.NoSourceAvailableException
import com.jesuslcorominas.aim.data.remote.ResultsSource
import com.jesuslcorominas.aim.data.remote.SelaeSource
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SourceLogTest {
    private class Source(
        override val name: String,
        val answer: () -> DrawResults?,
    ) : ResultsSource {
        override suspend fun results(
            numbers: Set<String>,
            drawYear: Int,
        ): DrawResults? = answer()
    }

    private val lines = mutableListOf<String>()

    /** Lines without the duration, which changes from run to run. */
    private fun logged() = lines.map { it.replace(Regex(" ms=\\d+$"), "") }

    private fun state(year: Int = 2026) =
        """{"estadoCelebracionLNAC":true,"sorteoEnCelebracionLNAC":{"anyo":$year,
        |"drawIdNavidad":1332409102}}
        """.trimMargin()

    private val list =
        """{"importePorDefecto":2000,"compruebe":[{"decimo":"079432","prize":40000000}],"urlListadoOficial":""}"""

    private fun selae(vararg routes: Pair<String, Pair<HttpStatusCode, String>>) =
        SelaeSource(mockClient(*routes).first)

    @Test
    fun logsEachSourceAndTheOneUsedAtTheEndOfTheRound() =
        runTest {
            val blocked = selae("estadoCelebracionLNAC.json" to (HttpStatusCode.Forbidden to "<html>denied</html>"))
            val mirror = Source("RTVE mirror") { DrawResults(DrawStatus.IN_PROGRESS, mapOf("79432" to 40_000_000L)) }
            LotteryRepositoryImpl(listOf(blocked, mirror), lines::add).results(setOf("79432"), 2026)
            assertEquals(
                listOf(
                    "fuente=\"SELAE\" resultado=error motivo=http-403",
                    "fuente=\"RTVE mirror\" resultado=datos estado=IN_PROGRESS",
                    "ronda final=\"RTVE mirror\" estado=IN_PROGRESS",
                ),
                logged(),
            )
            assertTrue(lines.all { Regex(" ms=\\d+$").containsMatchIn(it) || it.startsWith("ronda") })
        }

    @Test
    fun tellsHtmlAndNoDataYetApartFromABlock() =
        runTest {
            val html = selae("estadoCelebracionLNAC.json" to ok("<html>challenge</html>"))
            val noData =
                selae(
                    "estadoCelebracionLNAC.json" to ok(state()),
                    "premioDecimoWeb" to ok("\"E019\""),
                )
            LotteryRepositoryImpl(listOf(html, noData), lines::add).results(setOf("79432"), 2026)
            assertEquals(
                listOf(
                    "fuente=\"SELAE\" resultado=error motivo=no-json",
                    "fuente=\"SELAE\" resultado=sin-datos",
                    "ronda final=ninguna estado=NOT_STARTED",
                ),
                logged(),
            )
        }

    @Test
    fun tellsTimeoutAndNetworkErrorsApartAndSaysWhenEverySourceFailed() =
        runTest {
            val slow = Source("SELAE") { throw HttpRequestTimeoutException("https://x", 30_000) }
            val offline = Source("RTVE mirror") { throw IOException("offline") }
            val other = Source("El País") { error("boom") }
            assertFailsWith<NoSourceAvailableException> {
                LotteryRepositoryImpl(listOf(slow, offline, other), lines::add).results(setOf("79432"), 2026)
            }
            assertEquals(
                listOf(
                    "fuente=\"SELAE\" resultado=error motivo=timeout",
                    "fuente=\"RTVE mirror\" resultado=error motivo=red",
                    "fuente=\"El País\" resultado=error motivo=otro",
                    "ronda final=ninguna error=todas-fallaron",
                ),
                logged(),
            )
        }

    @Test
    fun neverLogsTheUserNumbersOrAmounts() =
        runTest {
            val official =
                selae(
                    "estadoCelebracionLNAC.json" to ok(state()),
                    "premioDecimoWeb" to ok(list),
                )
            val results = LotteryRepositoryImpl(listOf(official), lines::add).results(setOf("79432"), 2026)
            assertEquals(mapOf("79432" to 40_000_000L), results.prizesPerDecimoCents)
            assertFalse(lines.any { "79432" in it || "40000000" in it || "400000" in it })
            assertEquals(2, lines.size)
        }
}
