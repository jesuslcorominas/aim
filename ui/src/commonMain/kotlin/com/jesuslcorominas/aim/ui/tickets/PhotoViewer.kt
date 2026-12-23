package com.jesuslcorominas.aim.ui.tickets

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.jesuslcorominas.aim.ui.PlatformBackHandler
import com.jesuslcorominas.aim.ui.theme.AimIcons

/** The whole photo of a ticket fitted to the screen, without zoom. Back or the cross close it. */
@Composable
fun PhotoViewer(
    photo: String,
    onClose: () -> Unit,
) {
    PlatformBackHandler(onClose)
    Box(Modifier.fillMaxSize().background(Color.Black).systemBarsPadding()) {
        TicketPhoto(photo, "Foto del boleto", Modifier.fillMaxSize(), ContentScale.Fit)
        IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)) {
            Icon(AimIcons.Close, contentDescription = "Cerrar", tint = Color.White)
        }
    }
}
