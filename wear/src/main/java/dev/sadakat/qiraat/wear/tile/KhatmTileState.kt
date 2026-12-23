package dev.sadakat.qiraat.wear.tile

import dev.sadakat.qiraat.core.data.link.KhatmMessage
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus

/** What the Khatm tile shows. */
sealed interface KhatmTileState {
    /** There is no plan, or the phone never told of one: plans are made there. */
    data object NoPlan : KhatmTileState

    /** The phone hasn't been met for so long that today's portion isn't known. */
    data object OutOfTouch : KhatmTileState

    /** Today's portion has something left to hear. */
    data class Portion(val status: KhatmStatus) : KhatmTileState

    data object PortionHeard : KhatmTileState

    data object GoalHeard : KhatmTileState
}

/** The tile's state from the phone's last [message], on [today] (days since 1970). */
fun khatmTileStateOf(message: KhatmMessage?, today: Long): KhatmTileState {
    if (message == null || message.days.isEmpty()) return KhatmTileState.NoPlan
    val status = message.statusOn(today)
    return when {
        status == null -> KhatmTileState.OutOfTouch
        status.isGoalHeard -> KhatmTileState.GoalHeard
        status.isPortionHeard -> KhatmTileState.PortionHeard
        else -> KhatmTileState.Portion(status)
    }
}
