package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.data.local.SettingsTicketRepository
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTicketRepositoryTest {
    @Test
    fun persistsTheStateAcrossInstances() =
        runTest {
            val settings = MapSettings()
            val state =
                AppState(
                    tickets = listOf(Ticket("07834", 2_000, 100_000, 100_000), Ticket("00001", 500)),
                    drawStatus = DrawStatus.PROVISIONAL,
                    lastCheckEpochMillis = 42,
                    lastCheckFailed = true,
                )
            val first = SettingsTicketRepository(settings)
            first.update { state }
            assertEquals(state, first.state.value)
            assertEquals(state, SettingsTicketRepository(settings).current())
        }

    @Test
    fun startsEmptyAndSurvivesCorruptData() =
        runTest {
            assertEquals(AppState(), SettingsTicketRepository(MapSettings()).current())
            val corrupt = MapSettings("aim.state" to "{not json")
            assertEquals(AppState(), SettingsTicketRepository(corrupt).current())
        }

    @Test
    fun readsWhatTheAppStoredInThe2026Draw() =
        runTest {
            val stored =
                """{"tickets":[""" +
                    """{"number":"07834","amountCents":2000,"prizePerDecimoCents":2000,"notifiedPrizeCents":2000},""" +
                    """{"number":"00001","amountCents":500,"prizePerDecimoCents":0}],""" +
                    """"drawStatus":"OFFICIAL","lastCheckEpochMillis":1797944400000}"""
            val settings = MapSettings("aim.state" to stored)
            val repository = SettingsTicketRepository(settings)
            assertEquals(
                AppState(
                    tickets = listOf(Ticket("07834", 2_000, 2_000, 2_000), Ticket("00001", 500, 0)),
                    drawStatus = DrawStatus.OFFICIAL,
                    lastCheckEpochMillis = 1_797_944_400_000,
                ),
                repository.current(),
            )
            // The literal is what the app writes, not only something it can read.
            repository.update { it }
            assertEquals(stored, settings.getString("aim.state", ""))
        }

    @Test
    fun updatesStartFromWhatIsStored() =
        runTest {
            val settings = MapSettings()
            val ui = SettingsTicketRepository(settings)
            val background = SettingsTicketRepository(settings)
            background.update { it.copy(tickets = listOf(Ticket("11111", 2_000))) }
            ui.update { it.copy(drawStatus = DrawStatus.IN_PROGRESS) }
            assertEquals(listOf(Ticket("11111", 2_000)), ui.current().tickets)
        }
}
