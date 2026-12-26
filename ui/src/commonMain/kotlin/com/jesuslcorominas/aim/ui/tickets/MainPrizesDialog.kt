package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.NumberFamily

private const val FIFTH_PRIZES_PER_ROW = 4

/** The main prizes of the draw over the list. Closed with back or a tap outside: it has no button. */
@Composable
fun MainPrizesDialog(
    prizes: MainPrizesPanel,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // The margin is left out of the size, not added as padding: a tap on padding would not close it.
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = AimColors.Background,
            modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(0.92f),
        ) {
            Column {
                Text(
                    "Premios mayores ${prizes.year}",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .background(AimColors.Blue)
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .semantics { heading() },
                )
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PrizeGroup(prizes.first, fontSize = 34.sp, modifier = Modifier.padding(horizontal = 32.dp))
                    HorizontalDivider(color = AimColors.Border)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrizeGroup(prizes.second, fontSize = 24.sp, modifier = Modifier.weight(1f))
                        PrizeGroup(prizes.third, fontSize = 24.sp, modifier = Modifier.weight(1f))
                    }
                    HorizontalDivider(color = AimColors.Border)
                    PrizeGroup(prizes.fourth, fontSize = 20.sp, perRow = prizes.fourth.numbers.size)
                    HorizontalDivider(color = AimColors.Border)
                    PrizeGroup(prizes.fifth, fontSize = 15.sp, perRow = FIFTH_PRIZES_PER_ROW)
                    Disclaimer()
                }
            }
        }
    }
}

/** Title, numbers and prize of a block. Each number says all of it to a screen reader, so the texts are silent. */
@Composable
private fun PrizeGroup(
    group: MainPrizeGroup,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    perRow: Int = 1,
) {
    Column(
        modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            group.title,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = AimColors.BlueDark,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {},
        )
        group.numbers.chunked(perRow).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { PrizeNumber(it, fontSize, Modifier.weight(1f)) }
            }
        }
        Text(
            group.prize,
            fontSize = 13.sp,
            color = AimColors.TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.clearAndSetSemantics {},
        )
    }
}

@Composable
private fun PrizeNumber(
    number: MainPrizeNumber,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (number.owned) AimColors.Orange else AimColors.Surface,
        border = BorderStroke(1.dp, if (number.owned) AimColors.Orange else AimColors.Border),
        modifier = modifier.clearAndSetSemantics { contentDescription = number.description },
    ) {
        Box(Modifier.padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            // Shrinks instead of being cut when the system font is large.
            Text(
                number.number,
                fontFamily = NumberFamily,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.05.em,
                maxLines = 1,
                softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = fontSize),
                color =
                    when {
                        number.owned -> AimColors.OnOrange
                        number.pending -> AimColors.TextMuted
                        else -> AimColors.Blue
                    },
            )
        }
    }
}
