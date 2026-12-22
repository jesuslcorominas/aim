package com.jesuslcorominas.aim.ui.tickets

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesuslcorominas.aim.ui.PlatformBackHandler
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.AimIcons

/** The draws of previous years, the latest first, with nothing to edit. */
@Composable
fun HistoryScreen(
    draws: List<PastDrawItem>,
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
                    "Sorteos anteriores",
                    style = MaterialTheme.typography.titleLarge,
                    fontSize = 24.sp,
                    color = Color.White,
                )
            }
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                draws.forEachIndexed { index, draw ->
                    item(key = draw.year) {
                        PastDrawHeader(draw, Modifier.padding(top = if (index == 0) 0.dp else 20.dp))
                    }
                    items(draw.items, key = { "${draw.year}-${it.number}" }) { TicketCard(it) }
                }
                item { Disclaimer(Modifier.padding(top = 8.dp)) }
            }
        }
    }
}

@Composable
private fun PastDrawHeader(
    draw: PastDrawItem,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            "SORTEO DE ${draw.year}",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = AimColors.BlueDark,
            modifier = Modifier.padding(horizontal = 4.dp).semantics { heading() },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Total("JUGADO", draw.totalPlayed, highlighted = false, modifier = Modifier.weight(1f))
            Total("GANADO", draw.totalWon, highlighted = true, modifier = Modifier.weight(1f))
        }
        draw.note?.let {
            Text(it, fontSize = 13.sp, color = AimColors.TextMuted, modifier = Modifier.padding(horizontal = 4.dp))
        }
    }
}
