package com.jesuslcorominas.aim.core

import com.jesuslcorominas.aim.core.model.MainPrizeCategory
import com.jesuslcorominas.aim.core.model.MainPrizes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MainPrizesTest {
    private val drawn2026 =
        "11076 41078 65539 83256 63042 46081 80438 94529 91256 09445 54028 68127 42599".split(" ")

    @Test
    fun categoriesFollowTheOrderOfTheSummary() {
        val expected =
            listOf(MainPrizeCategory.FIRST, MainPrizeCategory.SECOND, MainPrizeCategory.THIRD) +
                List(2) { MainPrizeCategory.FOURTH } +
                List(8) { MainPrizeCategory.FIFTH }
        assertEquals(expected, MainPrizes.CATEGORIES)
        assertEquals(13, MainPrizes.COUNT)
    }

    @Test
    fun prizesPerDecimoAreTheOnesOfTheDraw() {
        assertEquals(
            listOf(40_000_000L, 12_500_000L, 5_000_000L, 2_000_000L, 600_000L),
            MainPrizeCategory.entries.map { it.prizePerDecimoCents },
        )
    }

    @Test
    fun aKnownNumberIsKeptWhenTheNewerSummaryStillHasItPending() {
        val stored = MainPrizes(2026, listOf("11076") + List(12) { null })
        val newer = MainPrizes(2026, listOf<String?>(null, "41078") + List(11) { null })
        assertEquals(listOf("11076", "41078") + List(11) { null }, stored.mergedWith(newer).numbers)
    }

    @Test
    fun theNewerNumberWinsAndAnotherYearReplacesEverything() {
        val stored = MainPrizes(2025, drawn2026)
        val newer = MainPrizes(2026, List(13) { null })
        assertEquals(newer, stored.mergedWith(newer))
        val updated = MainPrizes(2026, List(13) { "00001" })
        assertEquals(updated, MainPrizes(2026, drawn2026).mergedWith(updated))
    }

    @Test
    fun completeOnlyWhenEveryPrizeIsDrawn() {
        assertTrue(MainPrizes(2026, drawn2026).isComplete)
        assertFalse(MainPrizes(2026, drawn2026.dropLast(1) + null).isComplete)
    }

    @Test
    fun refusesAWrongNumberOfPrizes() {
        assertFailsWith<IllegalArgumentException> { MainPrizes(2026, drawn2026.drop(1)) }
    }
}
