package com.jesuslcorominas.aim.core.scan

/** A piece of recognised text and its box in the image (any unit, y growing downwards). */
data class TextBox(
    val text: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/**
 * Puts the recognised pieces back into printed lines. OCR returns a number and its amount as separate
 * pieces when they are far apart ("Nº 67890 ......... 2 €"); pieces whose vertical centres fall within
 * half a line of each other are one line, read left to right.
 */
object TextLines {
    fun merge(boxes: List<TextBox>): List<String> {
        val lines = mutableListOf<MutableList<TextBox>>()
        boxes
            .filter { it.text.isNotBlank() }
            .sortedBy { it.centre() }
            .forEach { box ->
                val line = lines.lastOrNull()
                if (line != null && box.centre() - line.last().centre() <= line.height() / 2) {
                    line += box
                } else {
                    lines += mutableListOf(box)
                }
            }
        return lines.map { line -> line.sortedBy { it.left }.joinToString(" ") { it.text.trim() } }
    }

    private fun TextBox.centre() = (top + bottom) / 2

    private fun List<TextBox>.height() = maxOf { it.bottom - it.top }
}
