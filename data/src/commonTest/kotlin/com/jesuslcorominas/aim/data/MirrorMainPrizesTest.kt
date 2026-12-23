package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.data.remote.MirrorSource
import com.jesuslcorominas.aim.data.remote.UnexpectedResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class MirrorMainPrizesTest {
    @Test
    fun finishedDrawHasTheThirteenMainPrizesInOrder() =
        runTest {
            val (client, calls) = mockClient("LoteriaNavidadResumen.json" to ok(FINISHED_2026))
            val prizes = MirrorSource(client).mainPrizes(2026)!!
            assertEquals(2026, prizes.year)
            assertEquals(
                "11076 41078 65539 83256 63042 46081 80438 94529 91256 09445 54028 68127 42599".split(" "),
                prizes.numbers,
            )
            assertEquals(listOf("${MirrorSource.BASE_URL}/LoteriaNavidadResumen.json"), calls)
        }

    @Test
    fun drawInProgressHasPendingPrizesAndPadsShortNumbers() =
        runTest {
            val (client, _) = mockClient("LoteriaNavidadResumen.json" to ok(IN_PROGRESS_2026))
            val prizes = MirrorSource(client).mainPrizes(2026)!!
            assertEquals(
                List(5) { null } +
                    listOf("46081", "80438", "94529", "91256", "09445", "54028") +
                    List(2) { null },
                prizes.numbers,
            )
        }

    @Test
    fun anotherYearOrAnErrorFlagMeansNoSummary() =
        runTest {
            val (lastYear, _) = mockClient("Resumen" to ok(FINISHED_2026))
            assertNull(MirrorSource(lastYear).mainPrizes(2027))
            val flagged = FINISHED_2026.replace("\"error\": 0", "\"error\": 1")
            val (inactive, _) = mockClient("Resumen" to ok(flagged))
            assertNull(MirrorSource(inactive).mainPrizes(2026))
        }

    @Test
    fun aMissingOrWrongPrizeRefusesTheWholeSummary() =
        runTest {
            val missing = FINISHED_2026.replace("\"numero7\": 80438,", "")
            val notANumber = FINISHED_2026.replace("\"numero7\": 80438", "\"numero7\": \"x\"")
            val outOfRange = FINISHED_2026.replace("\"numero7\": 80438", "\"numero7\": 100000")
            for (body in listOf(missing, notANumber, outOfRange)) {
                val (client, _) = mockClient("Resumen" to ok(body))
                val error = assertFailsWith<UnexpectedResponseException> { MirrorSource(client).mainPrizes(2026) }
                assertEquals(UnexpectedResponseException.Reason.UnexpectedShape, error.reason)
            }
        }

    @Test
    fun failsWhenTheSummaryIsDown() =
        runTest {
            val (client, _) = mockClient("Resumen" to (HttpStatusCode.BadGateway to ""))
            val error = assertFailsWith<UnexpectedResponseException> { MirrorSource(client).mainPrizes(2026) }
            assertIs<UnexpectedResponseException.Reason.HttpStatus>(error.reason)
            assertEquals(502, (error.reason as UnexpectedResponseException.Reason.HttpStatus).code)
        }

    private companion object {
        /** Real answer of 22-12-2026 at about 22:50, after the draw. */
        val FINISHED_2026 =
            """
            {
              "timestamp": 1797951765,
              "status": 4,
              "year": 2026,
              "numero1": 11076,
              "numero2": 41078,
              "numero3": 65539,
              "numero4": 83256,
              "numero5": 63042,
              "numero6": 46081,
              "numero7": 80438,
              "numero8": 94529,
              "numero9": 91256,
              "numero10": 9445,
              "numero11": 54028,
              "numero12": 68127,
              "numero13": 42599,
              "fraseSorteoPDF": "",
              "fraseListaPDF": "",
              "listaPDF": "",
              "urlAudio": "",
              "error": 0,
              "correctedAt": 1797951765,
              "prizeTotal": 14000000,
              "verificationMethod": "draw_tables",
              "sourceUrl": "https://www.loteriasyapuestas.es/es/loteria-nacional/tablas-y-alambres.provisional"
            }
            """.trimIndent()

        /** Real answer of 22-12-2026 at about 10:37, during the draw, trimmed. */
        val IN_PROGRESS_2026 =
            """
            {
              "timestamp": 1797932240,
              "status": 1,
              "year": 2026,
              "numero1": -1,
              "numero2": -1,
              "numero3": -1,
              "numero4": -1,
              "numero5": -1,
              "numero6": 46081,
              "numero7": 80438,
              "numero8": 94529,
              "numero9": 91256,
              "numero10": 9445,
              "numero11": 54028,
              "numero12": -1,
              "numero13": -1,
              "error": 0
            }
            """.trimIndent()
    }
}
