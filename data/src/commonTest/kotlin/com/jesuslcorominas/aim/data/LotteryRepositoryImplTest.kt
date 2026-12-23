package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.data.remote.LotteryRepositoryImpl
import com.jesuslcorominas.aim.data.remote.MainPrizesSource
import com.jesuslcorominas.aim.data.remote.NoSourceAvailableException
import com.jesuslcorominas.aim.data.remote.ResultsSource
import com.jesuslcorominas.aim.data.remote.UnexpectedResponseException
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LotteryRepositoryImplTest {
    private class Source(
        override val name: String,
        val answer: () -> DrawResults?,
    ) : ResultsSource {
        var calls = 0

        override suspend fun results(
            numbers: Set<String>,
            drawYear: Int,
        ): DrawResults? {
            calls++
            return answer()
        }
    }

    private val data = DrawResults(DrawStatus.IN_PROGRESS, mapOf("00001" to 2_000L))

    @Test
    fun firstSourceWithDataWins() =
        runTest {
            val blocked = Source("a") { error("403") }
            val mirror = Source("b") { data }
            val last = Source("c") { error("never") }
            assertEquals(data, LotteryRepositoryImpl(listOf(blocked, mirror, last)).results(setOf("00001"), 2026))
            assertEquals(0, last.calls)
        }

    @Test
    fun noDataAnywhereMeansNotStarted() =
        runTest {
            val repo = LotteryRepositoryImpl(listOf(Source("a") { error("403") }, Source("b") { null }))
            assertEquals(DrawResults(DrawStatus.NOT_STARTED, emptyMap()), repo.results(setOf("00001"), 2026))
        }

    @Test
    fun failsWhenEverySourceFails() =
        runTest {
            val repo = LotteryRepositoryImpl(listOf(Source("a") { error("403") }, Source("b") { error("down") }))
            assertFailsWith<NoSourceAvailableException> { repo.results(setOf("00001"), 2026) }
        }

    private class Summary(
        val answer: () -> MainPrizes?,
    ) : MainPrizesSource {
        override val name = "RTVE mirror"

        override suspend fun mainPrizes(drawYear: Int): MainPrizes? = answer()
    }

    private val gordo = MainPrizes(2026, listOf("11076") + List(12) { null })

    @Test
    fun theSummaryLeavesOneLineWithoutNumbersOrUrls() =
        runTest {
            val lines = mutableListOf<String>()
            val repo = LotteryRepositoryImpl(emptyList(), lines::add, Summary { gordo })
            assertEquals(gordo, repo.mainPrizes(2026))
            assertNull(LotteryRepositoryImpl(emptyList(), lines::add, Summary { null }).mainPrizes(2026))
            val down = LotteryRepositoryImpl(emptyList(), lines::add, Summary { throw unexpected() })
            assertFailsWith<UnexpectedResponseException> { down.mainPrizes(2026) }

            assertEquals(3, lines.size)
            assertTrue(lines[0].startsWith("resumen fuente=\"RTVE mirror\" resultado=datos ms="), lines[0])
            assertTrue(lines[1].startsWith("resumen fuente=\"RTVE mirror\" resultado=sin-datos ms="), lines[1])
            assertTrue(
                lines[2].startsWith("resumen fuente=\"RTVE mirror\" resultado=error motivo=respuesta-inesperada ms="),
                lines[2],
            )
            lines.forEach {
                assertFalse("11076" in it || "http" in it, it)
            }
        }

    @Test
    fun withoutSummarySourceThereIsNoSummary() =
        runTest {
            val lines = mutableListOf<String>()
            assertNull(LotteryRepositoryImpl(emptyList(), lines::add).mainPrizes(2026))
            assertEquals(emptyList(), lines)
        }

    private fun unexpected() = UnexpectedResponseException("RTVE mirror", "numero1 missing")
}
