package com.jesuslcorominas.aim.data.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull

internal val lenientJson = Json { ignoreUnknownKeys = true }

/** Thrown when a source answers something that is not the JSON it documents (an HTML error page, a block). */
internal class UnexpectedResponseException(
    source: String,
    detail: String,
    val reason: Reason = Reason.UnexpectedShape,
) : IllegalStateException("$source: $detail") {
    /** Why the answer was refused, for the device log (no response text goes there). */
    sealed interface Reason {
        data class HttpStatus(
            val code: Int,
        ) : Reason

        data object NotJson : Reason

        data object UnexpectedShape : Reason
    }
}

internal fun parseJson(
    source: String,
    body: String,
): JsonElement =
    try {
        lenientJson.parseToJsonElement(body)
    } catch (
        @Suppress("SwallowedException") e: IllegalArgumentException,
    ) {
        throw UnexpectedResponseException(
            source,
            "not JSON: ${body.take(80)}",
            UnexpectedResponseException.Reason.NotJson,
        )
    }

/** A number from a JSON value written either as a number or as a string. */
internal val JsonElement.looseLong: Long?
    get() = (this as? JsonPrimitive)?.let { it.longOrNull ?: it.content.trim().toLongOrNull() }

internal fun parseJsonObject(
    source: String,
    body: String,
): kotlinx.serialization.json.JsonObject =
    parseJson(source, body) as? kotlinx.serialization.json.JsonObject
        ?: throw UnexpectedResponseException(
            source,
            "not a JSON object: ${body.take(80)}",
            UnexpectedResponseException.Reason.NotJson,
        )
