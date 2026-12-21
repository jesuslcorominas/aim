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
