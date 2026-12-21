package com.jesuslcorominas.aim.data.remote

/** Fixed tag of the source lines in the system log: `adb logcat -s AimSources`. */
internal const val SOURCE_LOG_TAG = "AimSources"

/** Writes one line to the system log (logcat on Android). Never pass user numbers or amounts. */
internal expect fun logSourceEvent(message: String)
