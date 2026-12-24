package dev.sadakat.qiraat.shared.presentation.roots

import dev.sadakat.qiraat.core.domain.player.QuranWord

/** What the word sheet's controls do. */
data class WordSheetActions(
    val onDismiss: () -> Unit = {},
    /** Says the word; null where its time in the recitation isn't known. */
    val onHear: (() -> Unit)? = null,
    val onStep: (by: Int) -> Unit = {},
    val onShowMore: () -> Unit = {},
    val onOpenPlace: (QuranWord) -> Unit = {},
)
