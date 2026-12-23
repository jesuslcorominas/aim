package com.jesuslcorominas.aim.ui.scan

import androidx.compose.runtime.Composable

/** What a scan gives back to the screen. */
sealed interface ScanEvent {
    /** The photo is taken or chosen and its text is being read. */
    data object Reading : ScanEvent

    /** The lines of text read from the photo, top to bottom, and the photo (a platform URI) if it can be kept. */
    data class Text(
        val lines: List<String>,
        val photo: String? = null,
    ) : ScanEvent

    data object Cancelled : ScanEvent

    data object Failed : ScanEvent
}

/** Takes or picks a photo of a ticket and reads its text on the device (no network). */
interface TicketScanner {
    /** False where there is no camera (iOS simulator). */
    val canTakePhoto: Boolean

    fun takePhoto()

    fun pickImage()
}

@Composable
expect fun rememberTicketScanner(onEvent: (ScanEvent) -> Unit): TicketScanner
