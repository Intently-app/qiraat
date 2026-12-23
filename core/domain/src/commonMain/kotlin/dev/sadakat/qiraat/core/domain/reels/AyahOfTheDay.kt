package dev.sadakat.qiraat.core.domain.reels

import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.AyahRefParser

/**
 * One ayah for each day, the same all day and everywhere. All of [ayahs] come before any comes again.
 */
object AyahOfTheDay {

    /**
     * Chosen by hand: words of mercy, patience, remembrance and du'a that can be read by themselves, short
     * enough for a widget to show whole with their meaning. In Quran order.
     */
    val ayahs: List<AyahRef> = (
        "1:5 2:152 3:132 3:150 4:28 6:103 6:162 7:199 7:204 9:119 10:62 11:115 " +
            "13:29 14:41 15:49 15:56 15:98 15:99 16:128 20:7 20:8 20:25 20:46 " +
            "21:107 23:115 23:118 24:56 26:80 26:83 30:17 33:3 33:41 33:42 33:70 36:58 37:180 " +
            "39:62 42:43 45:36 51:55 51:56 51:58 53:43 54:17 55:13 55:60 55:78 56:74 " +
            "57:3 64:13 67:1 67:12 67:14 68:4 70:5 71:10 73:8 74:7 76:25 85:14 87:1 " +
            "87:14 87:17 91:9 93:3 93:4 93:5 93:11 94:5 94:8 96:1 96:3 97:3 99:7 108:2"
        ).split(' ').map { ref -> ref.split(':').let { (surah, ayah) -> AyahRef(surah.toInt(), ayah.toInt()) } }

    /** The ayah of [day] (days since 1970). */
    fun of(day: Long): AyahRef = ayahs[(day * STRIDE).mod(ayahs.size)]

    /** From day to day, far enough to be in another surah; prime, so that it goes through all of them. */
    private const val STRIDE = 31L
}
