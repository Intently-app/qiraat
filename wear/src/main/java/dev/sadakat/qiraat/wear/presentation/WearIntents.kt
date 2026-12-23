package dev.sadakat.qiraat.wear.presentation

/**
 * Intent extras [MainActivity] understands; the tile launches the app with them. The values keep
 * the app's former name, so tiles laid out by an older version still open the right screen.
 */
object WearIntents {
    /** Boolean extra: open straight on Now playing (the tile's Continue / Now playing action). */
    const val EXTRA_OPEN_NOW_PLAYING = "dev.sadakat.qandeel.wear.extra.OPEN_NOW_PLAYING"

    /** Boolean extra: also resume listening (the tile's Continue / Resume action). */
    const val EXTRA_RESUME_PLAYBACK = "dev.sadakat.qandeel.wear.extra.RESUME_PLAYBACK"

    /** Boolean extra: play today's portion of the Khatm plan (the Khatm tile's Play). */
    const val EXTRA_PLAY_KHATM = "dev.sadakat.qandeel.wear.extra.PLAY_KHATM"
}
