package com.jesuslcorominas.aim.data.local

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.repository.TicketRepository
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * Keeps the state as one JSON document in the platform key-value store (SharedPreferences on Android,
 * NSUserDefaults on iOS). The list is small, so a document is simpler than a database.
 */
internal class SettingsTicketRepository(
    private val settings: Settings,
) : TicketRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val mutex = Mutex()
    private val flow = MutableStateFlow(load())

    override val state: StateFlow<AppState> = flow

    override suspend fun current(): AppState = flow.value

    override suspend fun update(transform: (AppState) -> AppState): AppState =
        mutex.withLock {
            // The background job may have written since this instance loaded: start from what is stored.
            val updated = transform(load())
            settings.putString(KEY, json.encodeToString(StoredState.serializer(), StoredState.from(updated)))
            flow.value = updated
            updated
        }

    private fun load(): AppState {
        val raw = settings.getStringOrNull(KEY) ?: return AppState()
        return try {
            json.decodeFromString(StoredState.serializer(), raw).toState()
        } catch (
            @Suppress("SwallowedException") e: SerializationException,
        ) {
            AppState()
        }
    }

    @Serializable
    private data class StoredTicket(
        val number: String,
        val amountCents: Long,
        val prizePerDecimoCents: Long? = null,
        val notifiedPrizeCents: Long? = null,
        // Missing in what was stored before photos and notes.
        val photo: String? = null,
        val notes: String = "",
    ) {
        fun toTicket() = Ticket(number, amountCents, prizePerDecimoCents, notifiedPrizeCents, photo, notes)

        companion object {
            fun from(ticket: Ticket) =
                StoredTicket(
                    ticket.number,
                    ticket.amountCents,
                    ticket.prizePerDecimoCents,
                    ticket.notifiedPrizeCents,
                    ticket.photo,
                    ticket.notes,
                )
        }
    }

    @Serializable
    private data class StoredPastDraw(
        val year: Int,
        val tickets: List<StoredTicket> = emptyList(),
        val drawStatus: String = DrawStatus.UNKNOWN.name,
    ) {
        fun toPastDraw() = PastDraw(year, tickets.map { it.toTicket() }, statusOf(drawStatus))

        companion object {
            fun from(draw: PastDraw) =
                StoredPastDraw(draw.year, draw.tickets.map(StoredTicket::from), draw.drawStatus.name)
        }
    }

    @Serializable
    private data class StoredMainPrizes(
        val year: Int,
        val numbers: List<String?> = emptyList(),
    ) {
        /** Null when it does not hold every main prize: something else wrote it. */
        fun toMainPrizes() = if (numbers.size == MainPrizes.COUNT) MainPrizes(year, numbers) else null

        companion object {
            fun from(prizes: MainPrizes) = StoredMainPrizes(prizes.year, prizes.numbers)
        }
    }

    // The fields after lastCheckFailed are missing in what version 1.0.2 and earlier stored.
    @Serializable
    private data class StoredState(
        val version: Int = 1,
        val tickets: List<StoredTicket> = emptyList(),
        val drawStatus: String = DrawStatus.UNKNOWN.name,
        val lastCheckEpochMillis: Long? = null,
        val lastCheckFailed: Boolean = false,
        val drawYear: Int? = null,
        val history: List<StoredPastDraw> = emptyList(),
        val mainPrizes: StoredMainPrizes? = null,
    ) {
        fun toState() =
            AppState(
                tickets = tickets.map { it.toTicket() },
                drawStatus = statusOf(drawStatus),
                lastCheckEpochMillis = lastCheckEpochMillis,
                lastCheckFailed = lastCheckFailed,
                drawYear = drawYear,
                history = history.map { it.toPastDraw() },
                mainPrizes = mainPrizes?.toMainPrizes(),
            )

        companion object {
            fun from(state: AppState) =
                StoredState(
                    tickets = state.tickets.map(StoredTicket::from),
                    drawStatus = state.drawStatus.name,
                    lastCheckEpochMillis = state.lastCheckEpochMillis,
                    lastCheckFailed = state.lastCheckFailed,
                    drawYear = state.drawYear,
                    history = state.history.map(StoredPastDraw::from),
                    mainPrizes = state.mainPrizes?.let(StoredMainPrizes::from),
                )
        }
    }

    private companion object {
        const val KEY = "aim.state"

        fun statusOf(name: String) = DrawStatus.entries.firstOrNull { it.name == name } ?: DrawStatus.UNKNOWN
    }
}
