package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesuslcorominas.aim.ui.PlatformBackHandler
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.AimIcons
import com.jesuslcorominas.aim.ui.theme.NumberFamily

/** The numbers of the main prizes of the draw, read-only. */
@Composable
fun MainPrizesScreen(
    prizes: List<MainPrizeItem>,
    onBack: () -> Unit,
) {
    PlatformBackHandler(onBack)
    Scaffold(containerColor = AimColors.Background) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(AimColors.Blue)
                    .statusBarsPadding()
                    .padding(start = 4.dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBack) {
                    Icon(AimIcons.Back, contentDescription = "Volver", tint = Color.White)
                }
                Text(
                    "Premios mayores",
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 24.sp,
                    color = Color.White,
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                itemsIndexed(prizes, key = { index, _ -> index }) { _, prize -> MainPrizeCard(prize) }
                item { Disclaimer(Modifier.padding(top = 8.dp)) }
            }
        }
    }
}

@Composable
private fun MainPrizeCard(prize: MainPrizeItem) {
    val description =
        listOfNotNull(prize.title, prize.number, prize.prize, "Lo juegas".takeIf { prize.owned }).joinToString(", ")
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (prize.owned) AimColors.Orange else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, if (prize.owned) AimColors.Orange else AimColors.Border),
        modifier = Modifier.clearAndSetSemantics { contentDescription = description },
    ) {
        val muted = if (prize.owned) AimColors.OnOrange else AimColors.TextMuted
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    prize.title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (prize.owned) AimColors.OnOrange else AimColors.BlueDark,
                )
                Text(prize.prize, fontSize = 13.sp, color = muted)
                if (prize.owned) {
                    Text("Lo juegas", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AimColors.OnOrange)
                }
            }
            if (prize.pending) {
                Text(prize.number, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = AimColors.TextMuted)
            } else {
                Text(
                    prize.number,
                    fontFamily = NumberFamily,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    color = if (prize.owned) AimColors.OnOrange else AimColors.Blue,
                )
            }
        }
    }
}
