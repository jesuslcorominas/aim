package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.AimIcons
import com.jesuslcorominas.aim.ui.theme.NumberFamily

const val APP_NAME = "¿Ya soy millonario?"

@Composable
fun TicketsScreen(
    state: TicketsUiState,
    onCheckNow: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
) {
    Scaffold(
        containerColor = AimColors.Paper,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onAdd,
                containerColor = AimColors.Ink,
                contentColor = AimColors.Paper,
                icon = { Icon(AimIcons.Add, contentDescription = null) },
                text = { Text("Añadir", fontWeight = FontWeight.SemiBold) },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Header(state, onCheckNow)
            if (state.items.isEmpty()) {
                EmptyState(onAdd)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Text(
                            "Mis números · ${state.items.size}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AimColors.TextMuted,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                    items(state.items, key = { it.number }) { item ->
                        TicketRow(item, onEdit = { onEdit(item.number) }, onDelete = { onDelete(item.number) })
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(
    state: TicketsUiState,
    onCheckNow: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(AimColors.Ink)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                APP_NAME,
                style = MaterialTheme.typography.titleLarge,
                fontSize = 26.sp,
                color = AimColors.Paper,
                modifier = Modifier.weight(1f),
            )
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (state.checking) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = AimColors.Paper, strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onCheckNow) {
                        Icon(AimIcons.Refresh, contentDescription = "Comprobar ahora", tint = AimColors.Paper)
                    }
                }
            }
        }
        Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Total("Jugado", state.totalPlayed, highlighted = false, modifier = Modifier.weight(1f))
            Total("Ganado", state.totalWon, highlighted = true, modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.live) Box(Modifier.size(8.dp).background(AimColors.Live, CircleShape))
            Text(state.status, fontSize = 13.sp, color = AimColors.OnInkMuted)
        }
    }
}

@Composable
private fun Total(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (highlighted) AimColors.Gold else AimColors.Paper.copy(alpha = 0.08f)
    val content = if (highlighted) AimColors.OnGold else AimColors.Paper
    Column(modifier.background(background, RoundedCornerShape(14.dp)).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (highlighted) content else AimColors.OnInkMuted,
            fontWeight = FontWeight.SemiBold,
        )
        Text(value, fontFamily = NumberFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = content)
    }
}

@Composable
private fun TicketRow(
    item: TicketItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AimColors.Border),
    ) {
        Row(
            Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        item.number,
                        fontFamily = NumberFamily,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp,
                        color = AimColors.Ink,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${item.played} jugados",
                        fontSize = 13.sp,
                        color = AimColors.TextMuted,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }
                PrizeChip(item)
            }
            IconButton(onClick = onEdit) {
                Icon(AimIcons.Edit, contentDescription = "Editar ${item.number}", tint = AimColors.TextMuted)
            }
            IconButton(onClick = onDelete) {
                Icon(AimIcons.Delete, contentDescription = "Eliminar ${item.number}", tint = AimColors.Danger)
            }
        }
    }
}

@Composable
private fun PrizeChip(item: TicketItem) {
    val background = if (item.won) AimColors.Gold else AimColors.ChipNeutral
    val color = if (item.won) AimColors.OnGold else AimColors.TextMuted
    Text(
        item.prize,
        fontSize = 13.sp,
        fontWeight = if (item.won) FontWeight.SemiBold else FontWeight.Medium,
        color = color,
        modifier =
            Modifier
                .background(background, RoundedCornerShape(50))
                .padding(horizontal = 10.dp, vertical = 4.dp)
                .semantics { contentDescription = item.prize },
    )
}

@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(120.dp).background(AimColors.Gold.copy(alpha = 0.3f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(68.dp).background(AimColors.Gold, CircleShape), contentAlignment = Alignment.Center) {
                Text(
                    "22",
                    fontFamily = NumberFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = AimColors.Ink,
                )
            }
        }
        Spacer(Modifier.size(16.dp))
        Text("Aún no tienes números", style = MaterialTheme.typography.headlineSmall, color = AimColors.Ink)
        Spacer(Modifier.size(12.dp))
        Text(
            "Añade tus décimos y participaciones. Los comprobamos cada pocos minutos y te avisamos si toca.",
            textAlign = TextAlign.Center,
            color = AimColors.TextMuted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.size(20.dp))
        androidx.compose.material3.Button(
            onClick = onAdd,
            shape = RoundedCornerShape(16.dp),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        ) { Text("Añadir mi primer número", fontWeight = FontWeight.SemiBold) }
    }
}
