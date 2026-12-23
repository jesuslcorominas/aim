package com.jesuslcorominas.aim.ui.tickets

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider

@Composable
actual fun rememberTicketSharer(): TicketSharer {
    val context = LocalContext.current
    return remember(context) { AndroidTicketSharer(context) }
}

/**
 * Opens the system share sheet with the text of the number and, if it has one, its kept photo, shared
 * read-only through the FileProvider `<package>.scanfiles` (its `ticket-photos/` path, androidApp).
 */
private class AndroidTicketSharer(
    private val context: Context,
) : TicketSharer {
    override val canShare = true

    override fun share(item: TicketItem) {
        // The package name is the applicationId of the build: the Google Play id.
        val text = TicketsUiMapper.shareText(item.number, item.played, context.packageName)
        val photo = item.photo?.let { photoUri(it) }
        val send =
            Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_TEXT, text)
                if (photo == null) {
                    type = "text/plain"
                } else {
                    type = "image/jpeg"
                    putExtra(Intent.EXTRA_STREAM, photo)
                    // The chooser copies the clip and the grant to the app the user picks.
                    clipData = ClipData.newRawUri(null, photo)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
            }
        context.startActivity(Intent.createChooser(send, TicketsUiMapper.shareDescription(item.number)))
    }

    // Only a name the photo store gives, of a file still there; otherwise the text goes alone.
    private fun photoUri(name: String) =
        ticketPhotoFile(context, name)?.takeIf { it.isFile }?.let {
            try {
                FileProvider.getUriForFile(context, "${context.packageName}.scanfiles", it)
            } catch (
                @Suppress("SwallowedException") e: IllegalArgumentException,
            ) {
                null
            }
        }
}
