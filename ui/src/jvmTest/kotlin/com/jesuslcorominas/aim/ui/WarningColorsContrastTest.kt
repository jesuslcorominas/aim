package com.jesuslcorominas.aim.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.jesuslcorominas.aim.ui.theme.AimColors
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertTrue

class WarningColorsContrastTest {
    @Test
    fun warningTextOnWarningPanelMeetsWcagAa() {
        val ratio = contrast(AimColors.OnOrange, AimColors.WarningPanel)

        assertTrue(ratio >= 4.5f, "OnOrange on WarningPanel is $ratio:1, below WCAG AA 4.5:1")
    }

    /** WCAG 2.x contrast ratio between two colours. */
    private fun contrast(
        a: Color,
        b: Color,
    ): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (max(la, lb) + 0.05f) / (min(la, lb) + 0.05f)
    }
}
