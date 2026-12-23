package dev.sadakat.qiraat.shared.presentation.hifz

import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal

/** What the sheet has chosen, for [HifzViewModel.save]. */
data class HifzChoice(val goal: KhatmGoal, val newPerDay: Int, val repeats: Int, val lastSurahFirst: Boolean)

/** What Home's memorising card does. */
data class HifzActions(val onOpenPlan: () -> Unit = {}, val onOpenSession: () -> Unit = {})

/** What a memorising session's controls do. */
data class HifzSessionActions(
    val onClose: () -> Unit = {},
    val onPlayPause: () -> Unit = {},
    /** Hides the words, to recite without them. */
    val onHide: () -> Unit = {},
    val onHint: () -> Unit = {},
    val onListenAgain: () -> Unit = {},
    val onShow: () -> Unit = {},
    val onMark: (HifzMark) -> Unit = {},
)
