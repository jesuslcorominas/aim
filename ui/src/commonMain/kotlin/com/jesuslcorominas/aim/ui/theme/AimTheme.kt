package com.jesuslcorominas.aim.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Design tokens of docs/diseno/DESIGN.md: the look of the Spanish state lottery's website (white and
 * blue-grey panels, institutional blue, orange actions) without its logo or brand.
 */
object AimColors {
    val Background = Color(0xFFF1F4F6)
    val Surface = Color.White
    val Blue = Color(0xFF007AC0)
    val BlueDark = Color(0xFF005A8F)
    val OnBlueMuted = Color(0xFFD6E8F5)
    val Panel = Color(0xFFEDF2F6)
    val Border = Color(0xFFCDDEEE)
    val Orange = Color(0xFFFC8606)
    val OnOrange = Color(0xFF2B1600)

    /** Soft orange behind a warning that does not block, framed with [Orange] and written in [OnOrange]. */
    val WarningPanel = Color(0xFFFFF1E0)
    val Text = Color(0xFF2E2E2E)
    val TextMuted = Color(0xFF505050)
    val Danger = Color(0xFFC62828)
    val Live = Color(0xFF7CD992)
}

/** Sans for everything, bold and tabular for the numbers, as on the tickets' result panels. */
val NumberFamily = FontFamily.SansSerif

private val colors =
    lightColorScheme(
        primary = AimColors.Blue,
        onPrimary = Color.White,
        secondary = AimColors.Orange,
        onSecondary = AimColors.OnOrange,
        background = AimColors.Background,
        onBackground = AimColors.Text,
        surface = AimColors.Surface,
        onSurface = AimColors.Text,
        onSurfaceVariant = AimColors.TextMuted,
        outline = AimColors.Border,
        error = AimColors.Danger,
    )

private val typography =
    Typography(
        headlineSmall = TextStyle(fontFamily = NumberFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp),
        titleLarge = TextStyle(fontFamily = NumberFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    )

@Composable
fun AimTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
