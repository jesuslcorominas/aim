package com.jesuslcorominas.aim.data

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode

/** A client that answers each URL (matched by substring) with the given status and body. */
fun mockClient(vararg routes: Pair<String, Pair<HttpStatusCode, String>>): Pair<HttpClient, MutableList<String>> {
    val calls = mutableListOf<String>()
    val engine =
        MockEngine { request ->
            val url = request.url.toString()
            calls += url
            val (status, body) =
                routes.firstOrNull { url.contains(it.first) }?.second
                    ?: (HttpStatusCode.NotFound to "")
            respond(body, status)
        }
    return HttpClient(engine) { expectSuccess = false } to calls
}

fun ok(body: String) = HttpStatusCode.OK to body
