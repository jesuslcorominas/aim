package com.jesuslcorominas.aim.data

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.forDrawAt
import com.jesuslcorominas.aim.data.local.SettingsTicketRepository
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant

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
                    drawYear = 2028,
                    history =
                        listOf(
                            PastDraw(
                                2026,
                                listOf(Ticket("07834", 2_000, 2_000), Ticket("00001", 500)),
                                DrawStatus.OFFICIAL,
                            ),
                            PastDraw(2027, listOf(Ticket("07834", 2_000, 0)), DrawStatus.PROVISIONAL),
                        ),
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
    fun the2026DrawOfTheAppInProductionEndsInTheHistoryWithItsPrizes() =
        runTest {
            // The literal of version 1.0.2, updated after 24 March 2027; the second one was checked again in May.
            listOf(1_797_944_400_000, 1_809_943_200_000).forEach { lastCheck ->
                val stored =
                    """{"tickets":[""" +
                        """{"number":"07834","amountCents":2000,"prizePerDecimoCents":2000,""" +
                        """"notifiedPrizeCents":2000},""" +
                        """{"number":"00001","amountCents":500,"prizePerDecimoCents":0}],""" +
                        """"drawStatus":"PROVISIONAL","lastCheckEpochMillis":$lastCheck}"""
                val settings = MapSettings("aim.state" to stored)
                val autumn = Instant.parse("2027-10-01T10:00:00Z").toEpochMilliseconds()

                SettingsTicketRepository(settings).update { it.forDrawAt(autumn) }

                assertEquals(
                    AppState(
                        tickets = listOf(Ticket("07834", 2_000), Ticket("00001", 500)),
                        drawYear = 2027,
                        history =
                            listOf(
                                PastDraw(
                                    2026,
                                    listOf(Ticket("07834", 2_000, 2_000), Ticket("00001", 500, 0)),
                                    DrawStatus.PROVISIONAL,
                                ),
                            ),
                    ),
                    SettingsTicketRepository(settings).current(),
                )
            }
        }

    @Test
    fun readsWhatTheAppStoredWithTheHistoryAndBeforePhotosAndNotes() =
        runTest {
            val stored =
                """{"tickets":[""" +
                    """{"number":"07834","amountCents":2000,"prizePerDecimoCents":2000,"notifiedPrizeCents":2000},""" +
                    """{"number":"00001","amountCents":500}],""" +
                    """"drawStatus":"OFFICIAL","lastCheckEpochMillis":1829480400000,"drawYear":2027,""" +
                    """"history":[{"year":2026,"tickets":[{"number":"07834","amountCents":2000,""" +
                    """"prizePerDecimoCents":0}],"drawStatus":"OFFICIAL"}]}"""
            val settings = MapSettings("aim.state" to stored)
            val repository = SettingsTicketRepository(settings)
            assertEquals(
                AppState(
                    tickets =
                        listOf(
                            Ticket("07834", 2_000, 2_000, 2_000, photo = null, notes = ""),
                            Ticket("00001", 500),
                        ),
                    drawStatus = DrawStatus.OFFICIAL,
                    lastCheckEpochMillis = 1_829_480_400_000,
                    drawYear = 2027,
                    history = listOf(PastDraw(2026, listOf(Ticket("07834", 2_000, 0)), DrawStatus.OFFICIAL)),
                ),
                repository.current(),
            )
            // Without photo nor notes the document stays as it was.
            repository.update { it }
            assertEquals(stored, settings.getString("aim.state", ""))
        }

    @Test
    fun persistsPhotosAndNotes() =
        runTest {
            val settings = MapSettings()
            val tickets =
                listOf(
                    Ticket("07834", 2_000, photo = "4b1c.jpg", notes = "A medias con Ana: \"la del bar\"\nPagado ✓"),
                    Ticket("00001", 500, photo = "4b1c.jpg"),
                    Ticket("11111", 2_000, notes = "Lotería de Navidad, ñ y tildes"),
                )
            SettingsTicketRepository(settings).update { it.copy(tickets = tickets) }
            assertEquals(tickets, SettingsTicketRepository(settings).current().tickets)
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

    @Test
    fun keepsTheMainPrizesWithTheirPendingOnes() =
        runTest {
            val settings = MapSettings()
            val prizes = MainPrizes(2026, listOf("11076", null, "65539") + List(9) { null } + "42599")
            SettingsTicketRepository(settings).update { it.copy(drawYear = 2026, mainPrizes = prizes) }
            assertEquals(prizes, SettingsTicketRepository(settings).current().mainPrizes)
        }

    @Test
    fun readsWhatTheVersionWithHistoryStoredWithoutMainPrizes() =
        runTest {
            val stored =
                """{"tickets":[{"number":"07834","amountCents":2000}],"drawYear":2027,""" +
                    """"history":[{"year":2026,"tickets":[{"number":"07834","amountCents":2000,""" +
                    """"prizePerDecimoCents":2000}],"drawStatus":"OFFICIAL"}]}"""
            val state = SettingsTicketRepository(MapSettings("aim.state" to stored)).current()
            assertNull(state.mainPrizes)
            assertEquals(
                AppState(
                    tickets = listOf(Ticket("07834", 2_000)),
                    drawYear = 2027,
                    history = listOf(PastDraw(2026, listOf(Ticket("07834", 2_000, 2_000)), DrawStatus.OFFICIAL)),
                ),
                state,
            )
        }

    @Test
    fun mainPrizesWithoutThirteenPositionsAreDropped() =
        runTest {
            val stored = """{"tickets":[],"drawYear":2026,"mainPrizes":{"year":2026,"numbers":["11076",null]}}"""
            val state = SettingsTicketRepository(MapSettings("aim.state" to stored)).current()
            assertNull(state.mainPrizes)
            assertEquals(2026, state.drawYear)
        }
}
