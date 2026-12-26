package com.jesuslcorominas.aim.ui.tickets

import com.jesuslcorominas.aim.ui.scan.ScanReview

/** What the list screen shows. Texts are already formatted. */
data class TicketsUiState(
    val items: List<TicketItem> = emptyList(),
    /** What each number of the list plays, in cents: to warn when the same number is added again. */
    val playedByNumber: Map<String, Long> = emptyMap(),
    val totalPlayed: String = "0 €",
    val totalWon: String = "0 €",
    val status: String = "",
    val live: Boolean = false,
    val checking: Boolean = false,
    val form: TicketForm? = null,
    /** The way of adding the user chose to keep, or null to be asked every time. */
    val addSource: AddSource? = null,
    /** How the list is ordered; [items] already come in this order. */
    val sort: TicketSort = TicketSort.DEFAULT,
    val pendingDelete: String? = null,
    /** Reading the text of a photo. */
    val scanning: Boolean = false,
    val scanReview: ScanReview? = null,
    /** A one-off message (a photo that could not be read). */
    val message: String? = null,
    /** The draws of previous years, the latest first. Read-only. */
    val history: List<PastDrawItem> = emptyList(),
    /** The number turned to show its photo and notes; only one at a time. */
    val flippedNumber: String? = null,
    /** The number whose photo the user asked to take away, waiting for confirmation. */
    val pendingPhotoRemoval: String? = null,
    /** The photo shown full screen. */
    val viewingPhoto: String? = null,
    /** The main prizes of the draw; null when there is no summary of this draw. */
    val mainPrizes: MainPrizesPanel? = null,
)

data class TicketItem(
    val number: String,
    val played: String,
    val prize: String,
    val won: Boolean,
    /** Name of its photo in the [TicketPhotoStore], null when it has none (or it is gone). */
    val photo: String? = null,
    val notes: String = "",
)

/** The main prizes of the draw of [year], in the blocks of their popup. */
data class MainPrizesPanel(
    val year: Int,
    val first: MainPrizeGroup,
    val second: MainPrizeGroup,
    val third: MainPrizeGroup,
    val fourth: MainPrizeGroup,
    val fifth: MainPrizeGroup,
)

/** The [numbers] that win the same [prize], from the lowest to the highest, those not drawn yet last. */
data class MainPrizeGroup(
    val title: String,
    val prize: String,
    val numbers: List<MainPrizeNumber>,
)

/**
 * A number of a main prize, «-----» until drawn; [owned] when the user plays it. [description] is what
 * a screen reader says.
 */
data class MainPrizeNumber(
    val number: String,
    val pending: Boolean,
    val owned: Boolean,
    val description: String,
)

/** A draw of a previous year. [note] warns when its prizes may be incomplete. */
data class PastDrawItem(
    val year: Int,
    val items: List<TicketItem>,
    val totalPlayed: String,
    val totalWon: String,
    val note: String? = null,
)

/** The add or edit sheet. [originalNumber] is null when adding. */
data class TicketForm(
    val originalNumber: String? = null,
    val number: String = "",
    val amount: String = "20",
    val notes: String = "",
    val error: String? = null,
)
