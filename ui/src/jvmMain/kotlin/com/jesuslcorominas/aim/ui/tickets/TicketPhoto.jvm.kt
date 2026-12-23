package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

// No photos are kept here (NoTicketPhotoStore): nothing to draw nor to pick.
@Composable
actual fun TicketPhoto(
    photo: String,
    contentDescription: String?,
    modifier: Modifier,
    contentScale: ContentScale,
) {
    Box(modifier)
}

@Composable
actual fun rememberPhotoPicker(
    onPicked: (String) -> Unit,
    onCancelled: () -> Unit,
): PhotoPicker =
    remember {
        object : PhotoPicker {
            override val canTakePhoto = false
            override val canPickImage = false

            override fun takePhoto() = onCancelled()

            override fun pickImage() = onCancelled()
        }
    }
