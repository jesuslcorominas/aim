package com.jesuslcorominas.aim.core.model

/** The main prizes of the Christmas draw, with what a 20 € décimo wins in each. */
enum class MainPrizeCategory(
    val prizePerDecimoCents: Long,
) {
    FIRST(40_000_000),
    SECOND(12_500_000),
    THIRD(5_000_000),
    FOURTH(2_000_000),
    FIFTH(600_000),
}

/**
 * The numbers of the main prizes of the draw of [year], in the order of [CATEGORIES]: the first prize,
 * the second, the third, two fourth and eight fifth prizes.
 *
 * @property numbers five digits each, null for a prize not drawn yet. Always [COUNT] positions.
 */
data class MainPrizes(
    val year: Int,
    val numbers: List<String?>,
) {
    init {
        require(numbers.size == COUNT) { "Expected $COUNT main prizes, got ${numbers.size}" }
    }

    /** Whether every main prize has been drawn. */
    val isComplete: Boolean get() = numbers.all { it != null }

    /**
     * These prizes updated with [newer]. A number already known is kept when [newer] still has it
     * pending: a published number does not change. Prizes of another year are replaced.
     */
    fun mergedWith(newer: MainPrizes): MainPrizes {
        if (newer.year != year) return newer
        return copy(numbers = numbers.zip(newer.numbers) { known, latest -> latest ?: known })
    }

    companion object {
        val CATEGORIES: List<MainPrizeCategory> =
            listOf(MainPrizeCategory.FIRST, MainPrizeCategory.SECOND, MainPrizeCategory.THIRD) +
                List(2) { MainPrizeCategory.FOURTH } +
                List(8) { MainPrizeCategory.FIFTH }

        val COUNT: Int = CATEGORIES.size
    }
}
