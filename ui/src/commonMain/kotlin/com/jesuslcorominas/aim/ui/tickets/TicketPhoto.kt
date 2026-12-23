package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/**
 * The kept photo [photo] of a ticket, read at the size it takes on screen (a thumbnail never decodes the
 * whole photo). Nothing is drawn while it loads or where photos are not kept.
 */
@Composable
expect fun TicketPhoto(
    photo: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
)

/** Takes or picks a photo to keep with a number, without reading its text. */
interface PhotoPicker {
    /** False where there is no camera: the gallery is offered instead. */
    val canTakePhoto: Boolean

    /** False where photos are not kept. */
    val canPickImage: Boolean

    fun takePhoto()

    fun pickImage()
}

/** [onPicked] gets the photo as a platform URI, to give to [TicketPhotoStore.import]. */
@Composable
expect fun rememberPhotoPicker(
    onPicked: (String) -> Unit,
    onCancelled: () -> Unit,
): PhotoPicker
