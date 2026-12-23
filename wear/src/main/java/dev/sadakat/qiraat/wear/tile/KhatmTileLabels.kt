package dev.sadakat.qiraat.wear.tile

import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus

/** The Khatm tile's words, resolved from resources by the service. */
data class KhatmTileLabels(
    val name: String,
    val noPlan: String,
    val outOfTouch: String,
    val portionHeard: String,
    val goalHeard: String,
    val open: String,
    val play: String,
    /** "Day 3 of 30". */
    val day: (KhatmStatus) -> String,
    /** "Al-Baqara 142–202". */
    val portion: (KhatmStatus) -> String,
    /** "1 h 14 min left". */
    val left: (KhatmStatus) -> String,
    /** "8% of your Khatm heard". */
    val heard: (KhatmStatus) -> String,
)
