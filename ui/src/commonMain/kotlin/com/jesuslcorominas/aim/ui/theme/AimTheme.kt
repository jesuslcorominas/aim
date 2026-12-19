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

/** Design tokens of docs/diseno/DESIGN.md. */
object AimColors {
    val Paper = Color(0xFFFBF7EE)
    val Ink = Color(0xFF0E3B2E)
    val Gold = Color(0xFFE9C46A)
    val OnGold = Color(0xFF2A2005)
    val Text = Color(0xFF1C1B18)
    val TextMuted = Color(0xFF5C574B)
    val OnInkMuted = Color(0xFFD9D3C4)
    val Border = Color(0xFFE8E1D1)
    val ChipNeutral = Color(0xFFEFEBE1)
    val Danger = Color(0xFFB3261E)
    val Live = Color(0xFF7BD389)
}

/** Serif for the numbers and titles, like the print of a décimo. */
val NumberFamily = FontFamily.Serif

private val colors =
    lightColorScheme(
        primary = AimColors.Ink,
        onPrimary = AimColors.Paper,
        secondary = AimColors.Gold,
        onSecondary = AimColors.OnGold,
        background = AimColors.Paper,
        onBackground = AimColors.Text,
        surface = Color.White,
        onSurface = AimColors.Text,
        onSurfaceVariant = AimColors.TextMuted,
        outline = AimColors.Border,
        error = AimColors.Danger,
    )

private val typography =
    Typography(
        headlineSmall = TextStyle(fontFamily = NumberFamily, fontWeight = FontWeight.Bold, fontSize = 24.sp),
        titleLarge = TextStyle(fontFamily = NumberFamily, fontWeight = FontWeight.Bold, fontSize = 22.sp),
    )

@Composable
fun AimTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
