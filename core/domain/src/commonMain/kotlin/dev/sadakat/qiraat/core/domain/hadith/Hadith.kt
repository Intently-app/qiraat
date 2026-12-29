package dev.sadakat.qiraat.core.domain.hadith

import dev.sadakat.qiraat.core.domain.model.Track

/** The languages the hadith are read in, beside their Arabic. */
enum class HadithLanguage(val code: String) {
    ENGLISH("en"),
    BANGLA("bn"),
    ;

    companion object {
        /** The language of a listener whose recitation is followed by [translation]; English for Arabic alone. */
        fun of(translation: Track?): HadithLanguage = if (translation == Track.BANGLA) BANGLA else ENGLISH
    }
}

/** A subject the hadith are gathered under; [parent] is the wider one it belongs to, or null. */
data class HadithTopic(val id: Int, val name: String, val count: Int, val parent: Int?)

/** A hadith as a list names it. */
data class HadithTitle(val id: Int, val title: String)

/**
 * One hadith, every word the source's own: [attribution] says who narrated it and [grade] how sound it is, in the
 * wording its scholars chose. Nothing here is written, shortened or judged by the app.
 */
data class Hadith(
    val id: Int,
    val title: String,
    val arabic: String,
    val meaning: String,
    val attribution: String,
    val grade: String,
    /** The grade in Arabic: one word for all languages. */
    val gradeArabic: String,
    val explanation: String?,
    /** What it teaches, point by point. */
    val lessons: List<String>,
) {
    /**
     * The source calls it sahih and says nothing more. A longer grade is for a reader to weigh: it may name a
     * weaker narration beside it, or say that it is not sahih.
     */
    val isAuthentic: Boolean get() = gradeArabic == SAHIH

    private companion object {
        const val SAHIH = "صحيح"
    }
}
