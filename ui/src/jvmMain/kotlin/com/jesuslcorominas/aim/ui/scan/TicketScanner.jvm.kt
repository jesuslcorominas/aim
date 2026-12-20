package com.jesuslcorominas.aim.ui.scan

import androidx.compose.runtime.Composable

// The jvm target only runs tests: there is no camera.
@Composable
actual fun rememberTicketScanner(onEvent: (ScanEvent) -> Unit): TicketScanner =
    object : TicketScanner {
        override val canTakePhoto = false

        override fun takePhoto() = onEvent(ScanEvent.Failed)

        override fun pickImage() = onEvent(ScanEvent.Failed)
    }
