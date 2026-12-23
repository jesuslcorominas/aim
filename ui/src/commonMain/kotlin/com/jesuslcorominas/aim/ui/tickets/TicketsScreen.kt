package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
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
    onUnlockAddSource: () -> Unit,
    onEdit: (String) -> Unit,
    onDelete: (String) -> Unit,
    onSortChange: (TicketSort) -> Unit,
    onHistory: () -> Unit,
    onMainPrizes: () -> Unit,
    onFlip: (String) -> Unit,
    back: TicketBackActions,
) {
    Scaffold(
        containerColor = AimColors.Background,
        floatingActionButton = { AddButton(state.addSource, onAdd, onUnlockAddSource) },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(bottom = padding.calculateBottomPadding())) {
            Header(state, onCheckNow, onHistory, onMainPrizes)
            if (state.items.isEmpty()) {
                EmptyState(onAdd)
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "MIS NÚMEROS · ${state.items.size}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = AimColors.BlueDark,
                                modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                            )
                            SortSelector(state.sort, onSortChange)
                        }
                    }
                    items(state.items, key = { it.number }) { item ->
                        TicketRow(
                            item,
                            flipped = state.flippedNumber == item.number,
                            onFlip = { onFlip(item.number) },
                            onEdit = { onEdit(item.number) },
                            onDelete = { onDelete(item.number) },
                            back = back,
                        )
                    }
                    item { Disclaimer(Modifier.padding(top = 8.dp)) }
                }
            }
        }
    }
}

/**
 * «AÑADIR». With a kept way of adding it says which one and a tap goes straight there; a long press
 * forgets it and asks again.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AddButton(
    source: AddSource?,
    onAdd: () -> Unit,
    onUnlock: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val (icon, text) =
        when (source) {
            null -> AimIcons.Add to "AÑADIR"
            AddSource.PHOTO -> AimIcons.Camera to "AÑADIR CON FOTO"
            AddSource.GALLERY -> AimIcons.Image to "AÑADIR DE GALERÍA"
            AddSource.MANUAL -> AimIcons.Edit to "AÑADIR A MANO"
        }
    Surface(
        color = AimColors.Orange,
        contentColor = AimColors.OnOrange,
        shape = RoundedCornerShape(8.dp),
        shadowElevation = 6.dp,
        modifier =
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClickLabel = text,
                    onLongClickLabel = if (source != null) "Cambiar forma de añadir" else null,
                    onLongClick =
                        if (source != null) {
                            {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                onUnlock()
                            }
                        } else {
                            null
                        },
                    onClick = onAdd,
                ),
    ) {
        Row(
            Modifier.height(56.dp).padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(icon, contentDescription = null)
            Text(text, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
        }
    }
}

/** «Premio ▾» next to the list title: opens the three orders, with the active one marked. */
@Composable
private fun SortSelector(
    sort: TicketSort,
    onSortChange: (TicketSort) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        Text(
            "${sort.label} ▾",
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            color = AimColors.BlueDark,
            modifier =
                Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable(onClickLabel = "Cambiar el orden", role = Role.Button) { open = true }
                    .heightIn(min = 48.dp)
                    .wrapContentHeight()
                    .padding(horizontal = 8.dp)
                    .semantics { contentDescription = "Ordenar por ${sort.label}" },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            TicketSort.entries.forEach { option ->
                val active = option == sort
                DropdownMenuItem(
                    text = {
                        Text(
                            option.label,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                            color = AimColors.BlueDark,
                        )
                    },
                    trailingIcon = if (active) ({ Text("✓", color = AimColors.Blue) }) else null,
                    onClick = {
                        open = false
                        onSortChange(option)
                    },
                )
            }
        }
    }
}

@Composable
private fun Header(
    state: TicketsUiState,
    onCheckNow: () -> Unit,
    onHistory: () -> Unit,
    onMainPrizes: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(AimColors.Blue)
            .statusBarsPadding()
            .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                APP_NAME,
                style = MaterialTheme.typography.titleLarge,
                fontSize = 24.sp,
                color = Color.White,
                modifier = Modifier.weight(1f),
            )
            if (state.mainPrizes != null) {
                IconButton(onClick = onMainPrizes) {
                    Icon(AimIcons.Trophy, contentDescription = "Premios mayores", tint = Color.White)
                }
            }
            if (state.history.isNotEmpty()) {
                IconButton(onClick = onHistory) {
                    Icon(AimIcons.History, contentDescription = "Sorteos anteriores", tint = Color.White)
                }
            }
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (state.checking) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    IconButton(onClick = onCheckNow) {
                        Icon(AimIcons.Refresh, contentDescription = "Comprobar ahora", tint = Color.White)
                    }
                }
            }
        }
        Row(Modifier.padding(end = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Total("JUGADO", state.totalPlayed, highlighted = false, modifier = Modifier.weight(1f))
            Total("GANADO", state.totalWon, highlighted = true, modifier = Modifier.weight(1f))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (state.live) Box(Modifier.size(8.dp).background(AimColors.Live, CircleShape))
            Text(state.status, fontSize = 13.sp, color = AimColors.OnBlueMuted)
        }
    }
}

@Composable
internal fun Total(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val background = if (highlighted) AimColors.Orange else Color.White
    val content = if (highlighted) AimColors.OnOrange else AimColors.BlueDark
    Column(modifier.background(background, RoundedCornerShape(8.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(
            label,
            fontSize = 12.sp,
            color = if (highlighted) content else AimColors.TextMuted,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
        )
        Text(value, fontFamily = NumberFamily, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = content)
    }
}

@Composable
private fun TicketRow(
    item: TicketItem,
    flipped: Boolean,
    onFlip: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    back: TicketBackActions,
) {
    FlippableTicket(item, flipped, onFlip, back) { modifier ->
        TicketCard(
            item,
            modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Ver foto y notas", role = Role.Button, onClick = onFlip),
        ) {
            IconButton(onClick = onEdit) {
                Icon(AimIcons.Edit, contentDescription = "Editar ${item.number}", tint = AimColors.TextMuted)
            }
            IconButton(onClick = onDelete) {
                Icon(AimIcons.Delete, contentDescription = "Eliminar ${item.number}", tint = AimColors.Danger)
            }
        }
    }
}

/** A number with what is played and its prize. Without [actions] it is read-only. */
@Composable
internal fun TicketCard(
    item: TicketItem,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AimColors.Border),
        modifier = modifier,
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
                        color = AimColors.Blue,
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
            actions()
        }
    }
}

@Composable
private fun PrizeChip(item: TicketItem) {
    val background = if (item.won) AimColors.Orange else AimColors.Panel
    val color = if (item.won) AimColors.OnOrange else AimColors.TextMuted
    Text(
        item.prize,
        fontSize = 13.sp,
        fontWeight = if (item.won) FontWeight.SemiBold else FontWeight.Medium,
        color = color,
        modifier =
            Modifier
                .background(background, RoundedCornerShape(4.dp))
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
            Modifier.size(120.dp).background(AimColors.Border, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(68.dp).background(AimColors.Orange, CircleShape), contentAlignment = Alignment.Center) {
                Text(
                    "22",
                    fontFamily = NumberFamily,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = AimColors.OnOrange,
                )
            }
        }
        Spacer(Modifier.size(16.dp))
        Text("Aún no tienes números", style = MaterialTheme.typography.headlineSmall, color = AimColors.BlueDark)
        Spacer(Modifier.size(12.dp))
        Text(
            "Añade tus décimos y participaciones con una foto o a mano. Los comprobamos cada pocos minutos y te avisamos si toca.",
            textAlign = TextAlign.Center,
            color = AimColors.TextMuted,
            fontSize = 15.sp,
            lineHeight = 22.sp,
        )
        Spacer(Modifier.size(20.dp))
        androidx.compose.material3.Button(
            onClick = onAdd,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AimColors.Orange, contentColor = AimColors.OnOrange),
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        ) { Text("AÑADIR MI PRIMER NÚMERO", fontWeight = FontWeight.Bold) }
        Spacer(Modifier.size(32.dp))
        Disclaimer()
    }
}

/** The app looks like the lottery's website, so it says in plain words that it is not the official one. */
@Composable
internal fun Disclaimer(modifier: Modifier = Modifier) {
    Text(
        "App no oficial, sin relación con Loterías y Apuestas del Estado. Comprueba siempre tus décimos en los canales oficiales.",
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = AimColors.TextMuted,
        textAlign = TextAlign.Center,
        modifier = modifier.fillMaxWidth(),
    )
}
