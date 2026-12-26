package com.jesuslcorominas.aim.ui

import com.jesuslcorominas.aim.core.model.AppState
import com.jesuslcorominas.aim.core.model.DrawStatus
import com.jesuslcorominas.aim.core.model.MainPrizes
import com.jesuslcorominas.aim.core.model.PastDraw
import com.jesuslcorominas.aim.core.model.PrizeNotification
import com.jesuslcorominas.aim.core.model.Ticket
import com.jesuslcorominas.aim.core.usecase.TicketError
import com.jesuslcorominas.aim.ui.tickets.MainPrizesPanel
import com.jesuslcorominas.aim.ui.tickets.TicketSort
import com.jesuslcorominas.aim.ui.tickets.TicketsUiMapper
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class TicketsUiMapperTest {
    @Test
    fun prizeTexts() {
        val pending = TicketsUiMapper.item(Ticket("00001", 2_000), DrawStatus.UNKNOWN)
        assertEquals("Pendiente de comprobar", pending.prize)
        assertFalse(pending.won)
        assertEquals(
            "Sin premio por ahora",
            TicketsUiMapper.item(Ticket("00001", 2_000, 0), DrawStatus.IN_PROGRESS).prize,
        )
        assertEquals("Sin premio", TicketsUiMapper.item(Ticket("00001", 2_000, 0), DrawStatus.OFFICIAL).prize)
        val refund = TicketsUiMapper.item(Ticket("00001", 500, 2_000), DrawStatus.OFFICIAL)
        assertEquals("Reintegro · 5 €", refund.prize)
        assertTrue(refund.won)
        assertEquals(
            "¡Premio! 100.000 €",
            TicketsUiMapper.item(Ticket("00001", 2_000, 10_000_000), DrawStatus.OFFICIAL).prize,
        )
    }

    @Test
    fun statusTexts() {
        val now = 10 * 60_000L
        assertEquals("Aún sin comprobar", TicketsUiMapper.status(AppState(), now))
        assertEquals(
            "Sorteo en curso · comprobado hace 3 min",
            TicketsUiMapper.status(
                AppState(drawStatus = DrawStatus.IN_PROGRESS, lastCheckEpochMillis = now - 3 * 60_000),
                now,
            ),
        )
        assertEquals(
            "El sorteo no ha empezado · comprobado ahora",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.NOT_STARTED, lastCheckEpochMillis = now), now),
        )
        assertEquals(
            "Sorteo terminado · lista provisional · no se pudo comprobar, se reintentará",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.PROVISIONAL, lastCheckFailed = true), now),
        )
        assertEquals(
            "Lista oficial de premios",
            TicketsUiMapper.status(AppState(drawStatus = DrawStatus.OFFICIAL), now),
        )
    }

    @Test
    fun countdownBeforeTheDraw() {
        fun at(iso: String) = TicketsUiMapper.status(AppState(), Instant.parse(iso).toEpochMilliseconds())
        val prefix = "El sorteo empieza el 22 de diciembre a las 9:00 · "
        assertEquals(prefix + "faltan 2 días", at("2026-12-20T07:00:00Z"))
        assertEquals(prefix + "falta 1 día y 23 h", at("2026-12-20T09:00:00Z"))
        assertEquals(prefix + "falta 1 día", at("2026-12-21T08:00:00Z"))
        assertEquals(prefix + "faltan 2 h 30 min", at("2026-12-22T05:30:00Z"))
        assertEquals(prefix + "faltan 1 min", at("2026-12-22T07:59:30Z"))
        assertEquals("Aún sin comprobar", at("2026-12-22T08:00:00Z"))
    }

    @Test
    fun totalsAndLiveFlag() {
        val state =
            AppState(
                listOf(Ticket("00001", 2_000, 2_000), Ticket("00002", 500), Ticket("00003", 1_000, 0)),
                DrawStatus.IN_PROGRESS,
            )
        val ui = TicketsUiMapper.map(state, 0)
        assertEquals("35 €", ui.totalPlayed)
        assertEquals("20 €", ui.totalWon)
        assertTrue(ui.live)
    }

    // Added in a mixed order: prizes of different size, refunds, no prize, never checked and repeated amounts.
    private val mixed =
        AppState(
            listOf(
                Ticket("90000", 2_000),
                Ticket("20000", 2_000, 0),
                Ticket("60000", 2_000, 2_000),
                Ticket("00500", 500),
                Ticket("30000", 2_000, 125_000),
                Ticket("40000", 1_000, 0),
                Ticket("50000", 2_000, 2_000),
                Ticket("10000", 4_000, 125_000),
            ),
            DrawStatus.OFFICIAL,
        )

    private fun numbers(sort: TicketSort) = TicketsUiMapper.map(mixed, 0, sort).items.map { it.number }

    @Test
    fun sortsByNumberAscending() {
        assertEquals(
            listOf("00500", "10000", "20000", "30000", "40000", "50000", "60000", "90000"),
            numbers(TicketSort.NUMBER),
        )
    }

    @Test
    fun sortsByPlayedDescendingWithTiesByNumber() {
        assertEquals(
            listOf("10000", "20000", "30000", "50000", "60000", "90000", "40000", "00500"),
            numbers(TicketSort.PLAYED),
        )
    }

    @Test
    fun sortsByPrizeDescendingWithPendingLast() {
        assertEquals(
            listOf("10000", "30000", "50000", "60000", "20000", "40000", "00500", "90000"),
            numbers(TicketSort.PRIZE),
        )
    }

    @Test
    fun sortsByPrizeByDefault() {
        assertEquals(numbers(TicketSort.PRIZE), TicketsUiMapper.map(mixed, 0).items.map { it.number })
        assertEquals(TicketSort.PRIZE, TicketSort.DEFAULT)
    }

    @Test
    fun sortingOnlyChangesTheOrderOfTheRows() {
        val byNumber = TicketsUiMapper.map(mixed, 0, TicketSort.NUMBER)
        TicketSort.entries.forEach { sort ->
            val ui = TicketsUiMapper.map(mixed, 0, sort)
            assertEquals(byNumber.totalPlayed, ui.totalPlayed)
            assertEquals(byNumber.totalWon, ui.totalWon)
            assertEquals(byNumber.playedByNumber, ui.playedByNumber)
            assertEquals(byNumber.items.toSet(), ui.items.toSet())
            assertTrue(TicketsUiMapper.map(AppState(), 0, sort).items.isEmpty())
        }
    }

    @Test
    fun aNewDrawDoesNotShowThePrizesOfTheYearBefore() {
        fun millis(iso: String) = Instant.parse(iso).toEpochMilliseconds()
        listOf(DrawStatus.OFFICIAL, DrawStatus.IN_PROGRESS).forEach { status ->
            val old = mixed.copy(drawStatus = status, lastCheckEpochMillis = millis("2026-12-22T13:00:00Z"))
            listOf("2027-11-15T10:00:00Z", "2027-12-22T08:00:00Z").forEach { now ->
                val ui = TicketsUiMapper.map(old, millis(now))
                assertEquals(setOf("Pendiente de comprobar"), ui.items.map { it.prize }.toSet())
                assertTrue(ui.items.none { it.won })
                assertEquals("0 €", ui.totalWon)
                assertEquals("155 €", ui.totalPlayed)
                assertFalse(ui.live)
                assertFalse("Lista oficial" in ui.status)
            }
            assertEquals("Aún sin comprobar", TicketsUiMapper.map(old, millis("2027-12-22T08:00:00Z")).status)
            assertEquals(
                TicketsUiMapper.map(mixed, 0).totalWon,
                TicketsUiMapper.map(old, millis("2027-03-23T22:59:59Z")).totalWon,
            )
        }
    }

    @Test
    fun theHistoryShowsEachYearWithItsTotals() {
        val state =
            AppState(
                tickets = listOf(Ticket("00001", 2_000)),
                drawYear = 2028,
                history =
                    listOf(
                        PastDraw(
                            2026,
                            listOf(Ticket("00001", 2_000, 0), Ticket("00002", 500), Ticket("00003", 1_000, 125_000)),
                            DrawStatus.OFFICIAL,
                        ),
                        PastDraw(2027, listOf(Ticket("00001", 2_000, 0)), DrawStatus.IN_PROGRESS),
                    ),
            )
        val ui = TicketsUiMapper.map(state, Instant.parse("2028-11-15T10:00:00Z").toEpochMilliseconds())
        assertEquals("0 €", ui.totalWon)
        assertEquals("20 €", ui.totalPlayed)
        val (y2027, y2026) = ui.history
        assertEquals(listOf(2027, 2026), listOf(y2027.year, y2026.year))
        assertEquals("35 €", y2026.totalPlayed)
        assertEquals("625 €", y2026.totalWon)
        assertEquals(
            listOf("00003" to "¡Premio! 625 €", "00001" to "Sin premio", "00002" to "Sin comprobar"),
            y2026.items.map { it.number to it.prize },
        )
        assertEquals(null, y2026.note)
        // Checked for the last time with the draw on: a prize may have come later.
        assertEquals("Sin premio en la última comprobación", y2027.items.single().prize)
        assertTrue("pueden faltar premios" in y2027.note.orEmpty())
    }

    @Test
    fun aFinishedCycleIsInTheHistoryEvenBeforeItIsArchived() {
        val old = mixed.copy(drawYear = 2026)

        fun historyAt(iso: String) = TicketsUiMapper.map(old, Instant.parse(iso).toEpochMilliseconds()).history
        assertTrue(historyAt("2027-03-23T22:59:59Z").isEmpty())
        assertEquals(2026, historyAt("2027-03-23T23:00:00Z").single().year)
        // Never checked at all: nothing to warn about, every number says so.
        val unchecked = AppState(listOf(Ticket("00001", 2_000)), drawYear = 2026)
        val draw =
            TicketsUiMapper
                .map(unchecked, Instant.parse("2027-04-01T00:00:00Z").toEpochMilliseconds())
                .history
                .single()
        assertEquals("Sin comprobar", draw.items.single().prize)
        assertEquals(null, draw.note)
    }

    @Test
    fun ticketsCarryTheirPhotoAndNotesAndAMissingPhotoIsNone() {
        val state =
            AppState(
                listOf(
                    Ticket("00573", 2_000, photo = "a.jpg", notes = "A medias"),
                    Ticket("11111", 2_000, photo = "gone.jpg"),
                    Ticket("22222", 2_000),
                ),
            )
        val items = TicketsUiMapper.map(state, 0, TicketSort.NUMBER) { it == "a.jpg" }.items
        assertEquals(listOf("a.jpg", null, null), items.map { it.photo })
        assertEquals(listOf("A medias", "", ""), items.map { it.notes })
    }

    @Test
    fun textsOfTheBackOfATicket() {
        assertEquals("Foto del 00573. Toca para verla a pantalla completa", TicketsUiMapper.photoDescription("00573"))
        assertEquals("Sin imagen", TicketsUiMapper.NO_PHOTO)
        assertEquals("Hacer una foto del 00573", TicketsUiMapper.takePhotoDescription("00573"))
        assertEquals("Notas: A medias con Ana", TicketsUiMapper.notesDescription("A medias con Ana"))
        assertEquals("Sin notas. Toca para añadir", TicketsUiMapper.notesDescription(""))
        assertEquals("¿Quitar la foto del 00573?", TicketsUiMapper.removePhotoTitle("00573"))
        assertEquals("Las notas no pueden pasar de 500 caracteres", TicketsUiMapper.error(TicketError.NOTES_TOO_LONG))
    }

    @Test
    fun shareTextHasTheNumberThePlayedAmountAndTheStoreLink() {
        assertEquals(
            "Juego el 00573 (40 €) en el Sorteo de Navidad\n" +
                "Con ¿Ya soy millonario?: https://play.google.com/store/apps/details?id=com.jesuslcorominas.aim",
            TicketsUiMapper.shareText("00573", "40 €", "com.jesuslcorominas.aim"),
        )
        assertEquals("Compartir 00573", TicketsUiMapper.shareDescription("00573"))
    }

    @Test
    fun shareTextUsesTheListAmountAndLeavesOutThePrizeAndTheNotes() {
        val state =
            AppState(
                listOf(
                    Ticket("00573", 125_000, 10_000_000, notes = "A medias con Ana"),
                    Ticket("11111", 250),
                ),
                drawStatus = DrawStatus.OFFICIAL,
            )
        val texts =
            TicketsUiMapper.map(state, 0, TicketSort.NUMBER).items.map {
                TicketsUiMapper.shareText(it.number, it.played, "id")
            }
        assertEquals(
            listOf(
                "Juego el 00573 (1.250 €) en el Sorteo de Navidad",
                "Juego el 11111 (2,50 €) en el Sorteo de Navidad",
            ),
            texts.map { it.lineSequence().first() },
        )
        texts.forEach {
            assertFalse("Ana" in it)
            assertFalse("Premio" in it || "premio" in it)
            assertFalse("100.000" in it)
        }
    }

    @Test
    fun errorsAndFormAmounts() {
        TicketError.entries.forEach { assertTrue(TicketsUiMapper.error(it).isNotBlank()) }
        assertEquals("1250", TicketsUiMapper.amountForForm(125_000))
        assertEquals("2,50", TicketsUiMapper.amountForForm(250))
    }

    @Test
    fun notificationTexts() {
        val prize = PrizeNotification("07834", 2_000, 125_000)
        assertEquals("¡El 07834 tiene premio!", NotificationText.title(prize))
        assertEquals("Por tus 20 € te tocan 1.250 €.", NotificationText.body(prize))
    }

    private val duringTheDraw = Instant.parse("2026-12-22T10:00:00Z").toEpochMilliseconds()
    private val drawn2026 =
        MainPrizes(2026, "11076 41078 65539 83256 63042 46081 80438 94529 91256 09445 54028 68127 42599".split(" "))

    @Test
    fun noMainPrizesWithoutASummaryOfThisDraw() {
        val numbers = listOf(Ticket("11076", 2_000))
        assertNull(TicketsUiMapper.map(AppState(numbers, drawYear = 2026), duringTheDraw).mainPrizes)
        val lastYear = AppState(numbers, drawYear = 2026, mainPrizes = MainPrizes(2025, drawn2026.numbers))
        assertNull(TicketsUiMapper.map(lastYear, duringTheDraw).mainPrizes)
    }

    private fun mainPrizes(
        prizes: MainPrizes,
        tickets: List<Ticket> = emptyList(),
        now: Long = duringTheDraw,
    ) = TicketsUiMapper.map(AppState(tickets, drawYear = prizes.year, mainPrizes = prizes), now).mainPrizes!!

    private fun MainPrizesPanel.groups() = listOf(first, second, third, fourth, fifth)

    @Test
    fun aSummaryWithNothingDrawnYetShowsEveryPrizeAsPending() {
        val groups = mainPrizes(MainPrizes(2026, List(13) { null })).groups()
        assertEquals(listOf(1, 1, 1, 2, 8), groups.map { it.numbers.size })
        assertTrue(groups.flatMap { it.numbers }.all { it.pending && it.number == "-----" && !it.owned })
        assertEquals(
            "El Gordo, Pendiente, 400.000 € al décimo",
            groups
                .first()
                .numbers
                .single()
                .description,
        )
    }

    @Test
    fun mainPrizesTakeTheYearOfTheirDraw() {
        assertEquals(2026, mainPrizes(drawn2026).year)
        val nextDraw = Instant.parse("2027-12-22T10:00:00Z").toEpochMilliseconds()
        assertEquals(2027, mainPrizes(drawn2026.copy(year = 2027), now = nextDraw).year)
    }

    @Test
    fun mainPrizesInBlocksWithTheirPrizePerDecimo() {
        val groups = mainPrizes(drawn2026).groups()
        assertEquals(
            listOf("El Gordo", "Segundo premio", "Tercer premio", "Cuartos premios", "Quintos premios"),
            groups.map { it.title },
        )
        assertEquals(
            listOf("400.000 €", "125.000 €", "50.000 €", "20.000 €", "6.000 €").map { "$it al décimo" },
            groups.map { it.prize },
        )
        assertEquals(listOf("11076", "41078", "65539"), groups.take(3).map { it.numbers.single().number })
        assertTrue(groups.flatMap { it.numbers }.none { it.pending })
    }

    @Test
    fun fourthAndFifthPrizesGoFromLowestToHighestWithThePendingOnesLast() {
        val panel = mainPrizes(drawn2026.copy(numbers = drawn2026.numbers.map { n -> n.takeIf { it != "94529" } }))
        assertEquals(listOf("63042", "83256"), panel.fourth.numbers.map { it.number })
        assertEquals(
            listOf("09445", "42599", "46081", "54028", "68127", "80438", "91256", "-----"),
            panel.fifth.numbers.map { it.number },
        )
        assertEquals(
            listOf(7),
            panel.fifth.numbers.indices
                .filter { panel.fifth.numbers[it].pending },
        )
    }

    @Test
    fun aMainPrizeTheUserPlaysIsMarked() {
        val tickets = listOf(Ticket("09445", 2_000), Ticket("12345", 500))
        val pending = MainPrizes(2026, listOf<String?>(null) + drawn2026.numbers.drop(1))
        val owned = mainPrizes(pending, tickets).groups().flatMap { it.numbers }.filter { it.owned }
        assertEquals(listOf("Quinto premio, 09445, 6.000 € al décimo, Lo juegas"), owned.map { it.description })
    }
}
