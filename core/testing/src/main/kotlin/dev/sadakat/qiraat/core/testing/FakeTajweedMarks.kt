package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.model.TajweedMark
import dev.sadakat.qiraat.core.domain.repository.TajweedMarks

/** [TajweedMarks] from [bySurah], by surah and ayah; [requested] records each surah asked for. */
class FakeTajweedMarks(var bySurah: Map<Int, Map<Int, List<TajweedMark>>> = emptyMap()) : TajweedMarks {
    val requested = mutableListOf<Int>()

    override suspend fun marks(surah: Int): Map<Int, List<TajweedMark>> {
        requested += surah
        return bySurah[surah].orEmpty()
    }
}
