package dev.sadakat.qiraat.core.domain.reels

/**
 * Reels' own settings: [loop] plays the current passage again and again instead of moving on;
 * [hintSeen] is set once the user has swiped, so the "swipe up" hint shows only until then.
 */
data class ReelsPrefs(val loop: Boolean = false, val hintSeen: Boolean = false)
