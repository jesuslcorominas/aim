package com.jesuslcorominas.aim.data.remote

internal actual fun logSourceEvent(message: String) {
    println("$SOURCE_LOG_TAG: $message")
}
