package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.data.remote.ElPaisSource
import com.jesuslcorominas.aim.data.remote.MirrorSource
import com.jesuslcorominas.aim.data.remote.UnexpectedResponseException
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class MirrorAndElPaisSourceTest {
    private val mirrorList = """{"status":"1","2":"200","79432":"4000000","70048":"1251000"}"""

    @Test
    fun mirrorConvertsEurosPerBilleteToCentsPerDecimo() =
        runTest {
            val (client, _) =
                mockClient(
                    "CurrentStatus.json" to ok("""{"year":2026,"status":1,"state":"in_progress","error":0}"""),
                    "LoteriaNavidad.json" to ok(mirrorList),
                )
            val results = MirrorSource(client).results(setOf("79432", "00002", "12345"), 2026)!!
            assertEquals(DrawStatus.IN_PROGRESS, results.status)
            assertEquals(mapOf("79432" to 40_000_000L, "00002" to 2_000L), results.prizesPerDecimoCents)
        }

    @Test
    fun mirrorIgnoresLastYearsListAndNotStarted() =
        runTest {
            val (stale, staleCalls) = mockClient("CurrentStatus.json" to ok("""{"year":2025,"status":4}"""))
            assertNull(MirrorSource(stale).results(setOf("79432"), 2026))
            assertEquals(1, staleCalls.size)
            val (notStarted, _) = mockClient("CurrentStatus.json" to ok("""{"year":2026,"status":0}"""))
            assertNull(MirrorSource(notStarted).results(setOf("79432"), 2026))
        }

    @Test
    fun mirrorFailsWhenDown() =
        runTest {
            val (client, _) = mockClient("CurrentStatus.json" to (HttpStatusCode.BadGateway to ""))
            assertFailsWith<UnexpectedResponseException> { MirrorSource(client).results(setOf("1"), 2026) }
        }

    @Test
    fun elPaisReadsOneNumberAtATime() =
        runTest {
            val (client, calls) =
                mockClient(
                    "?s=1" to ok("""info={"status":4,"error":0}"""),
                    "?n=79432" to
                        ok(
                            """busqueda={"numero":79432,"premio":400000,"timestamp":1,"status":4,"error":0}""",
                        ),
                    "?n=2" to ok("""busqueda={"numero":2,"premio":0,"timestamp":1,"status":4,"error":0}"""),
                )
            val results = ElPaisSource(client).results(setOf("79432", "00002"), 2026)!!
            assertEquals(DrawStatus.OFFICIAL, results.status)
            assertEquals(mapOf("79432" to 40_000_000L), results.prizesPerDecimoCents)
            assertEquals(3, calls.size)
        }

    @Test
    fun elPaisPlaceholderMeansNoData() =
        runTest {
            val (client, _) = mockClient("?s=1" to ok("""busqueda={"error":1}"""))
            assertNull(ElPaisSource(client).results(setOf("79432"), 2026))
            val (notStarted, _) = mockClient("?s=1" to ok("""info={"status":0,"error":0}"""))
            assertNull(ElPaisSource(notStarted).results(setOf("79432"), 2026))
        }
}
