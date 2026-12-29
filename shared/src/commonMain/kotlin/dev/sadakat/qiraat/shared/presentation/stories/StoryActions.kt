package dev.sadakat.qiraat.shared.presentation.stories

import dev.sadakat.qiraat.core.domain.reels.ReelPassage

/** What a story's screen can do. */
data class StoryActions(
    val onShown: () -> Unit = {},
    val onHidden: () -> Unit = {},
    val onOpenScene: (index: Int) -> Unit = {},
    val onTouchPicture: () -> Unit = {},
    val onTogglePlay: () -> Unit = {},
    val onReadInContext: (ReelPassage) -> Unit = {},
    val onClose: () -> Unit = {},
)
