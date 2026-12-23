package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.QuranMeta

/** What a plan sets out to hear. */
sealed interface KhatmGoal {

    /** The goal's global ayahs, in the Quran's order. */
    val ayahs: List<Int>

    /** The goal as text, for the settings store. */
    fun encode(): String = when (this) {
        WholeQuran -> "quran"
        is JuzRange -> "juz:$from-$to"
        is Surahs -> "surahs:" + numbers.sorted().joinToString(",")
    }

    companion object {
        /** The inverse of [encode]; throws [IllegalArgumentException] for anything else. */
        fun decode(text: String): KhatmGoal = when {
            text == "quran" -> WholeQuran

            text.startsWith("juz:") -> text.removePrefix("juz:").split('-').map { it.toInt() }
                .let { JuzRange(it.first(), it.last()) }

            else -> Surahs(text.removePrefix("surahs:").split(',').map { it.toInt() }.toSet())
        }
    }

    data object WholeQuran : KhatmGoal {
        override val ayahs: List<Int> get() = (1..QuranMeta.TOTAL_AYAHS).toList()
    }

    /** Juz [from] to [to], both included. */
    data class JuzRange(val from: Int, val to: Int) : KhatmGoal {
        init {
            require(from in 1..to && to <= QuranMeta.JUZ_COUNT) { "Bad juz range $from-$to" }
        }

        override val ayahs: List<Int> get() = (first(from) until first(to + 1)).toList()

        private fun first(juz: Int) = if (juz > QuranMeta.JUZ_COUNT) {
            QuranMeta.TOTAL_AYAHS + 1
        } else {
            QuranMeta.juzStart(juz).let { QuranMeta.globalAyah(it.surah, it.ayah) }
        }
    }

    data class Surahs(val numbers: Set<Int>) : KhatmGoal {
        init {
            require(numbers.isNotEmpty() && numbers.all { it in 1..QuranMeta.SURAH_COUNT }) { "Bad surahs $numbers" }
        }

        override val ayahs: List<Int>
            get() = numbers.sorted().flatMap { surah ->
                val first = QuranMeta.globalAyah(surah, 1)
                first until first + QuranMeta.ayahCount(surah)
            }
    }
}
