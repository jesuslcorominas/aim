package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.DrawResults
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.data.remote.LotteryRepositoryImpl
import com.jesuslcorominas.aim.data.remote.NoSourceAvailableException
import com.jesuslcorominas.aim.data.remote.ResultsSource
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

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
}
