package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.player.QuranWord

/** The grammar of the Quran's words and where their roots occur, available offline. */
interface WordRoots {

    /** Each word of [surah] by ayah, as [dev.sadakat.qiraat.core.domain.model.ArabicWords] splits it. */
    suspend fun grammar(surah: Int): Map<Int, List<WordGrammar>>

    /** Every word with [root], in the Quran's order. */
    suspend fun places(root: String): List<QuranWord>
}
