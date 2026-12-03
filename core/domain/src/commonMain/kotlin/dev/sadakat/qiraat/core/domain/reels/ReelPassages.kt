package dev.sadakat.qiraat.core.domain.reels

import dev.sadakat.qiraat.core.domain.model.QuranMeta

/**
 * One reel: ayahs [from]..[to] of [surah], a whole thought (a passage never starts or stops
 * mid-sentence, nor crosses a ruku). [weight] is how often the shuffle offers it, relative to 1.
 */
data class ReelPassage(val surah: Int, val from: Int, val to: Int, val weight: Float = 1f) {
    init {
        require(surah in 1..QuranMeta.SURAH_COUNT) { "No surah $surah" }
        require(from in 1..to && to <= QuranMeta.ayahCount(surah)) { "Bad passage $surah:$from-$to" }
    }

    /** A stable id across versions of the table: `"2:255-257"`. */
    val id: String get() = "$surah:$from-$to"

    val ayahCount: Int get() = to - from + 1

    /** The global numbers (1..6236) of the passage's ayahs. */
    val globalAyahs: IntRange get() = QuranMeta.globalAyah(surah, from)..QuranMeta.globalAyah(surah, to)

    /** Whether [ayah] of [surah] is one of the passage's. */
    fun contains(surah: Int, ayah: Int): Boolean = surah == this.surah && ayah in from..to

    companion object {
        /** The inverse of [id]; null for anything else. */
        fun parse(id: String): ReelPassage? {
            val (surah, range) = id.split(':').takeIf { it.size == 2 } ?: return null
            val (from, to) = range.split('-').takeIf { it.size == 2 } ?: return null
            return runCatching {
                ReelPassage(surah.toInt(), from.toInt(), to.toInt())
            }.getOrNull()
        }
    }
}

/**
 * Every passage Reels can play, in Quran order: the whole Quran cut into short complete passages by
 * `scripts/build_reel_passages.py` (ruku boundaries from Tanzil's metadata, sentence ends from the
 * Saheeh International text), less the few ayahs too long for a reel.
 */
object ReelPassages {

    private const val FAVOURED = 1.4f
    private const val LONG = 0.7f

    val all: List<ReelPassage> by lazy {
        REEL_PASSAGES.flatMapIndexed { index, line -> parseSurah(index + 1, line) }
    }

    /** The passage with [id], or null if the table has none such. */
    fun byId(id: String): ReelPassage? = index[id]

    private val index: Map<String, ReelPassage> by lazy { all.associateBy { it.id } }

    /** One surah's line of the table: `from-to` and a weight letter, comma-separated. */
    internal fun parseSurah(surah: Int, line: String): List<ReelPassage> =
        line.split(',').filter { it.isNotBlank() }.map { item ->
            val range = item.dropLast(1).split('-')
            require(range.size == 2) { "Bad passage $surah:$item" }
            ReelPassage(surah, range[0].toInt(), range[1].toInt(), weightOf(item.last()))
        }

    private fun weightOf(letter: Char): Float = when (letter) {
        'n' -> 1f
        'f' -> FAVOURED
        'l' -> LONG
        'm' -> FAVOURED * LONG
        else -> throw IllegalArgumentException("Bad weight $letter")
    }
}
