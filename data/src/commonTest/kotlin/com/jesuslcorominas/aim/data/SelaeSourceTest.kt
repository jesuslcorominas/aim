package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.data.remote.SelaeSource
import com.jesuslcorominas.aim.data.remote.UnexpectedResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SelaeSourceTest {
    private fun state(
        inProgress: Boolean,
        year: Int = 2026,
    ) = """{"estadoCelebracionLNAC":$inProgress,"sorteoEnCelebracionLNAC":{"anyo":$year,"numero":102,
        |"drawId":1332409102,"drawIdNavidad":1332409102,"drawIdNinyo":1333909001,"min":0,"max":99999}}
        """.trimMargin()

    private val list =
        """{"tipoSorteo":"X","drawIdSorteo":"1332409102","importePorDefecto":2000,
          "compruebe":[{"decimo":"079432","prize":40000000,"prizeType":"G"},
                       {"decimo":"000002","prize":2000,"prizeType":"R"},
                       {"decimo":"012345","prize":10000,"prizeType":"Z"}],
          "urlListadoOficial":""}"""

    @Test
    fun readsPrizesOfTheRequestedNumbersDuringTheDraw() =
        runTest {
            val (client, calls) =
                mockClient(
                    "estadoCelebracionLNAC.json" to ok(state(inProgress = true)),
                    "premioDecimoWeb?idsorteo=1332409102" to ok(list),
                )
            val results = SelaeSource(client).results(setOf("79432", "00002", "11111"), 2026)!!
            assertEquals(DrawStatus.IN_PROGRESS, results.status)
            assertEquals(mapOf("79432" to 40_000_000L, "00002" to 2_000L), results.prizesPerDecimoCents)
            assertEquals(2, calls.size)
        }

    @Test
    fun scalesPrizesWhenTheDefaultPriceIsNotADecimo() =
        runTest {
            val (client, _) =
                mockClient(
                    "estadoCelebracionLNAC.json" to ok(state(inProgress = false)),
                    "premioDecimoWeb" to
                        ok(
                            """{"importePorDefecto":300,"compruebe":[{"decimo":"012714","prize":3000000}],"urlListadoOficial":"/x.pdf"}""",
                        ),
                )
            val results = SelaeSource(client).results(setOf("12714"), 2026)!!
            assertEquals(DrawStatus.OFFICIAL, results.status)
            assertEquals(20_000_000L, results.prizesPerDecimoCents["12714"])
        }

    @Test
    fun finishedWithoutOfficialListIsProvisional() =
        runTest {
            val (client, _) =
                mockClient(
                    "estadoCelebracionLNAC.json" to ok(state(inProgress = false)),
                    "premioDecimoWeb" to ok(list),
                )
            assertEquals(DrawStatus.PROVISIONAL, SelaeSource(client).results(setOf("79432"), 2026)!!.status)
        }

    @Test
    fun noDataBeforeTheDraw() =
        runTest {
            val (client, _) =
                mockClient(
                    "estadoCelebracionLNAC.json" to ok(state(inProgress = false)),
                    "premioDecimoWeb" to ok("\"E019\""),
                )
            assertNull(SelaeSource(client).results(setOf("79432"), 2026))
        }

    @Test
    fun noDataForAnotherYear() =
        runTest {
            val (client, calls) = mockClient("estadoCelebracionLNAC.json" to ok(state(inProgress = false, year = 2027)))
            assertNull(SelaeSource(client).results(setOf("79432"), 2026))
            assertEquals(1, calls.size)
        }

    @Test
    fun blockedOrHtmlAnswersFail() =
        runTest {
            val (blocked, _) = mockClient("estadoCelebracionLNAC.json" to (HttpStatusCode.Forbidden to "Access Denied"))
            assertFailsWith<UnexpectedResponseException> { SelaeSource(blocked).results(setOf("79432"), 2026) }
            val (html, _) = mockClient("estadoCelebracionLNAC.json" to ok("<html>nope</html>"))
            val error = assertFailsWith<UnexpectedResponseException> { SelaeSource(html).results(setOf("79432"), 2026) }
            assertTrue(error.message!!.contains("SELAE"))
        }
}
