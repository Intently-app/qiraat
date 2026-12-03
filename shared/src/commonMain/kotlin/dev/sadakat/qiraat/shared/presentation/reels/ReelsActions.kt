package dev.sadakat.qiraat.shared.presentation.reels

import dev.sadakat.qiraat.core.domain.reels.ReelPassage

/** What the Reels feed does. */
data class ReelsActions(
    val onShown: () -> Unit = {},
    val onHidden: () -> Unit = {},
    val onSettled: (page: Int) -> Unit = {},
    val onTogglePlay: () -> Unit = {},
    val onToggleSave: (ReelPassage) -> Unit = {},
    val onToggleLoop: () -> Unit = {},
    val onReadInContext: (ReelPassage) -> Unit = {},
    val onShare: (ReelPassage, PassageText) -> Unit = { _, _ -> },
    val onListenToSurah: (ReelPassage) -> Unit = {},
    val onDone: () -> Unit = {},
)
