package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.QuranMeta

/** What follows when a surah has been recited to its end. Pure: both players ask it there. */
object PlayOn {

    /**
     * The surah to begin (with its basmala) once [surah] has ended, or null to stop there: the listener
     * wants it so ([on] is false), a passage or a repeat was what played, the [sleep] timer stops at
     * the end of the surah, or it was An-Nas.
     */
    fun surahAfter(surah: Int, on: Boolean, isPassage: Boolean, repeat: RepeatSetting, sleep: SleepOption?): Int? {
        val stops = !on || isPassage || repeat != RepeatSetting.Off || sleep == SleepOption.EndOfSurah
        return (surah + 1).takeIf { !stops && surah < QuranMeta.SURAH_COUNT }
    }
}
