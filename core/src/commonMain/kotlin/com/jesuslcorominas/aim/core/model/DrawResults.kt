package com.jesuslcorominas.aim.core.model

/**
 * Results of the draw for a set of numbers.
 *
 * @property prizesPerDecimoCents accumulated prize of a 20 € décimo for each number that has one.
 * A number missing from the map has no prize.
 */
data class DrawResults(
    val status: DrawStatus,
    val prizesPerDecimoCents: Map<String, Long>,
)
