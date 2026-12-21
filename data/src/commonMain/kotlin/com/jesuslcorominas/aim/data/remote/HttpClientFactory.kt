package com.jesuslcorominas.aim.data.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout

/** The platform engine (OkHttp on Android and JVM, Darwin on iOS). */
internal expect fun platformHttpClient(): HttpClient

internal fun createHttpClient(): HttpClient =
    platformHttpClient().config {
        expectSuccess = false
        install(HttpTimeout) {
            requestTimeoutMillis = 30_000
            connectTimeoutMillis = 15_000
        }
    }
