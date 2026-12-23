package com.jesuslcorominas.aim.ui

import androidx.compose.runtime.Composable

/** The back button or gesture of Android goes to [onBack]. Elsewhere there is none: the screen has its own button. */
@Composable
expect fun PlatformBackHandler(onBack: () -> Unit)
