package dev.sadakat.qiraat.shared.presentation.reels

import dev.sadakat.qiraat.core.domain.reels.ReelPassage

/** What the saved passages list does. */
data class SavedActions(
    val onBack: () -> Unit = {},
    val onOpen: (ReelPassage) -> Unit = {},
    val onRemove: (ReelPassage) -> Unit = {},
)
