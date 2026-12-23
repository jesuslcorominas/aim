package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jesuslcorominas.aim.ui.theme.AimColors
import com.jesuslcorominas.aim.ui.theme.AimIcons

private const val FLIP_MILLIS = 400
private const val HALF_TURN = 180f
private const val QUARTER_TURN = 90f
private const val CAMERA_DISTANCE = 12f
private const val NOTES_LINES = 3

// Two rows of 48 dp buttons on the back: the front is never shorter, whatever the font size.
private val MIN_HEIGHT = 96.dp

/**
 * What the back of a ticket can do. Where the platform keeps no photos, both photo `can` flags are false;
 * where it does not share, [canShare] is.
 */
class TicketBackActions(
    val canTakePhoto: Boolean,
    val canPickImage: Boolean,
    val canShare: Boolean,
    val onShare: (TicketItem) -> Unit,
    val onPhotoClick: (photo: String) -> Unit,
    val onTakePhoto: (number: String) -> Unit,
    val onPickImage: (number: String) -> Unit,
    val onRemovePhoto: (number: String) -> Unit,
    val onNotes: (number: String) -> Unit,
)

/**
 * A ticket that turns over when tapped, to show its photo and notes on the back. The front sets the
 * height: the back takes the same box. Past a quarter of a turn the back is drawn, itself turned, so
 * nothing is ever seen mirrored.
 */
@Composable
internal fun FlippableTicket(
    item: TicketItem,
    flipped: Boolean,
    onFlip: () -> Unit,
    back: TicketBackActions,
    front: @Composable (Modifier) -> Unit,
) {
    val rotation by animateFloatAsState(if (flipped) HALF_TURN else 0f, tween(FLIP_MILLIS), label = "flip")
    val showingBack = rotation > QUARTER_TURN
    Box(
        Modifier.graphicsLayer {
            rotationY = rotation
            cameraDistance = CAMERA_DISTANCE * density
        },
    ) {
        front(
            Modifier
                .heightIn(min = MIN_HEIGHT)
                .graphicsLayer { alpha = if (showingBack) 0f else 1f }
                .then(if (showingBack) Modifier.clearAndSetSemantics {} else Modifier),
        )
        if (showingBack) {
            Box(Modifier.matchParentSize().graphicsLayer { rotationY = HALF_TURN }) {
                TicketBack(item, onFlip, back)
            }
        }
    }
}

@Composable
private fun TicketBack(
    item: TicketItem,
    onFlip: () -> Unit,
    actions: TicketBackActions,
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, AimColors.Border),
        modifier =
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClickLabel = "Volver a la cara delantera", role = Role.Button, onClick = onFlip),
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            PhotoSlot(item, actions)
            Notes(item, actions, Modifier.weight(1f).fillMaxHeight().padding(vertical = 8.dp))
            // Two rows at most, which MIN_HEIGHT fits: sharing next to the photo options, then back.
            Column(horizontalAlignment = Alignment.End) {
                val photoMenu = item.photo != null && (actions.canTakePhoto || actions.canPickImage)
                if (actions.canShare || photoMenu) {
                    Row {
                        if (actions.canShare) {
                            IconButton(onClick = { actions.onShare(item) }) {
                                Icon(
                                    AimIcons.Share,
                                    contentDescription = TicketsUiMapper.shareDescription(item.number),
                                    tint = AimColors.TextMuted,
                                )
                            }
                        }
                        if (photoMenu) PhotoMenu(item, actions)
                    }
                }
                IconButton(onClick = onFlip) {
                    Icon(AimIcons.Flip, contentDescription = "Volver", tint = AimColors.TextMuted)
                }
            }
        }
    }
}

/** The photo, or «sin imagen» with the camera to take one. */
@Composable
private fun PhotoSlot(
    item: TicketItem,
    actions: TicketBackActions,
) {
    val shape = RoundedCornerShape(6.dp)
    val photo = item.photo
    if (photo != null) {
        TicketPhoto(
            photo,
            contentDescription = null,
            modifier =
                Modifier
                    .size(72.dp)
                    .clip(shape)
                    .background(AimColors.Panel)
                    .clickable(role = Role.Image) { actions.onPhotoClick(photo) }
                    .semantics { contentDescription = TicketsUiMapper.photoDescription(item.number) },
        )
        return
    }
    val canAttach = actions.canTakePhoto || actions.canPickImage
    Column(
        Modifier
            .size(72.dp)
            .clip(shape)
            .background(AimColors.Panel)
            .then(
                if (canAttach) {
                    Modifier
                        .clickable(role = Role.Button) {
                            if (actions.canTakePhoto) {
                                actions.onTakePhoto(
                                    item.number,
                                )
                            } else {
                                actions.onPickImage(item.number)
                            }
                        }.clearAndSetSemantics {
                            contentDescription =
                                "${TicketsUiMapper.NO_PHOTO}. ${TicketsUiMapper.takePhotoDescription(item.number)}"
                        }
                } else {
                    Modifier.clearAndSetSemantics { contentDescription = TicketsUiMapper.NO_PHOTO }
                },
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        if (canAttach) {
            Icon(
                if (actions.canTakePhoto) AimIcons.Camera else AimIcons.Image,
                contentDescription = null,
                tint = AimColors.Blue,
            )
        }
        Text(TicketsUiMapper.NO_PHOTO, fontSize = 11.sp, color = AimColors.TextMuted)
    }
}

@Composable
private fun Notes(
    item: TicketItem,
    actions: TicketBackActions,
    modifier: Modifier,
) {
    Box(
        modifier
            .clip(RoundedCornerShape(4.dp))
            .clickable(role = Role.Button, onClickLabel = "Editar las notas") { actions.onNotes(item.number) }
            // Read once, as «Notas: …»: the text inside would be read again.
            .clearAndSetSemantics { contentDescription = TicketsUiMapper.notesDescription(item.notes) },
        contentAlignment = Alignment.CenterStart,
    ) {
        if (item.notes.isBlank()) {
            Text("Añade una nota", fontSize = 13.sp, color = AimColors.TextMuted)
        } else {
            Text(
                item.notes,
                fontSize = 13.sp,
                lineHeight = 17.sp,
                color = AimColors.BlueDark,
                maxLines = NOTES_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PhotoMenu(
    item: TicketItem,
    actions: TicketBackActions,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }) {
            Icon(
                AimIcons.More,
                contentDescription = TicketsUiMapper.photoOptionsDescription(item.number),
                tint = AimColors.TextMuted,
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            if (actions.canTakePhoto) {
                DropdownMenuItem(
                    text = { Text("Hacer otra foto") },
                    onClick = {
                        open = false
                        actions.onTakePhoto(item.number)
                    },
                )
            }
            if (actions.canPickImage) {
                DropdownMenuItem(
                    text = { Text("Elegir de la galería") },
                    onClick = {
                        open = false
                        actions.onPickImage(item.number)
                    },
                )
            }
            DropdownMenuItem(
                text = { Text("Quitar foto", color = AimColors.Danger) },
                onClick = {
                    open = false
                    actions.onRemovePhoto(item.number)
                },
            )
        }
    }
}
