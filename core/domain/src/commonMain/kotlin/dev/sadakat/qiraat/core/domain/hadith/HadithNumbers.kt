package dev.sadakat.qiraat.core.domain.hadith

/** A collection a hadith is looked up in; [letter] stands for it in the table. */
enum class HadithBook(internal val letter: Char) {
    BUKHARI('b'),
    MUSLIM('m'),
    ABU_DAWUD('d'),
    TIRMIDHI('t'),
    NASAI('n'),
    IBN_MAJAH('i'),
    AHMAD('a'),
}

/** Where a hadith is found: its [number] in [book], or null where that isn't known for certain. */
data class HadithReference(val book: HadithBook, val number: Int?)

/**
 * The hadith the source grades sahih with nothing added, and their numbers, which it mostly leaves out. The table is
 * made by `scripts/build_hadith_numbers.py`, which says how they are found.
 */
object HadithNumbers {

    /** Where the hadith [id] is found, the soundest collection first; empty for one that isn't in the table. */
    fun of(id: Int): List<HadithReference> = references[id].orEmpty()

    operator fun contains(id: Int): Boolean = id in references

    /** How many of these hadith the source's [topic] holds in [language]. */
    fun count(topic: Int, language: HadithLanguage): Int = counts[topic]?.get(language.ordinal) ?: 0

    private val references: Map<Int, List<HadithReference>> by lazy {
        rows(HADITH_NUMBERS).associate { row -> row[0].toInt() to row.drop(1).map(::reference) }
    }

    private val counts: Map<Int, List<Int>> by lazy {
        rows(HADITH_TOPIC_COUNTS).associate { row -> row[0].toInt() to row.drop(1).map(String::toInt) }
    }

    private fun rows(table: String) = table.trim().lineSequence().map { it.split(' ') }

    private fun reference(text: String) =
        HadithReference(HadithBook.entries.first { it.letter == text[0] }, text.drop(1).toIntOrNull())
}
