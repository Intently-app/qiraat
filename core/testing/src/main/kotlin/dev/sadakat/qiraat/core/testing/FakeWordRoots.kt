package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.repository.WordRoots

/** [WordRoots] from [bySurah], by surah and ayah, and [byRoot]. */
class FakeWordRoots(
    var bySurah: Map<Int, Map<Int, List<WordGrammar>>> = emptyMap(),
    var byRoot: Map<String, List<QuranWord>> = emptyMap(),
) : WordRoots {
    override suspend fun grammar(surah: Int): Map<Int, List<WordGrammar>> = bySurah[surah].orEmpty()

    /** What [places] waits for, or fails with. */
    var beforePlaces: suspend () -> Unit = {}

    override suspend fun places(root: String): List<QuranWord> {
        beforePlaces()
        return byRoot[root].orEmpty()
    }
}
