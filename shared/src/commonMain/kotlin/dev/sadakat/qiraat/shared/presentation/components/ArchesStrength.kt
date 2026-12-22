package dev.sadakat.qiraat.shared.presentation.components

/** How bright the voice arches may be behind text for it to be read across their brightest point at 4.5:1. */
internal enum class ArchesStrength(val alpha: Float) {
    /** Behind `ink`, and gold on a floating pane. */
    BEHIND_INK(0.22f),

    /** Behind bare gold word meanings too. */
    BEHIND_MEANINGS(0.15f),
}
