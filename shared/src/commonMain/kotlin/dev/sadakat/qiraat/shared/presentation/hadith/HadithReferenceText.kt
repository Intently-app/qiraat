package dev.sadakat.qiraat.shared.presentation.hadith

import dev.sadakat.qiraat.core.domain.hadith.HadithBook
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithNumbers
import dev.sadakat.qiraat.core.domain.hadith.HadithReference

/**
 * Where the hadith [id] can be looked up, in the language it is read in: "Sahih al-Bukhari 6864 · Sahih Muslim 1678".
 * A collection whose number isn't certain is named without one. Empty when none of them has it.
 */
internal fun hadithReferenceText(id: Int, language: HadithLanguage): String =
    HadithNumbers.of(id).joinToString(" · ") { it.text(language) }

private fun HadithReference.text(language: HadithLanguage): String {
    val name = when (language) {
        HadithLanguage.ENGLISH -> book.english
        HadithLanguage.BANGLA -> book.bangla
    }
    // Together on one line: a number alone says nothing.
    return if (number == null) name else "$name\u00A0${number.toString().inDigitsOf(language)}"
}

private fun String.inDigitsOf(language: HadithLanguage) =
    if (language == HadithLanguage.BANGLA) map { BANGLA_ZERO + (it - '0') }.joinToString("") else this

private const val BANGLA_ZERO = '\u09E6'

private val HadithBook.english: String
    get() = when (this) {
        HadithBook.BUKHARI -> "Sahih al-Bukhari"
        HadithBook.MUSLIM -> "Sahih Muslim"
        HadithBook.ABU_DAWUD -> "Sunan Abi Dawud"
        HadithBook.TIRMIDHI -> "Jami‘ at-Tirmidhi"
        HadithBook.NASAI -> "Sunan an-Nasa’i"
        HadithBook.IBN_MAJAH -> "Sunan Ibn Majah"
        HadithBook.AHMAD -> "Musnad Ahmad"
    }

/** Spelled as the source spells them in Bangla. */
private val HadithBook.bangla: String
    get() = when (this) {
        HadithBook.BUKHARI -> "সহীহ বুখারী"
        HadithBook.MUSLIM -> "সহীহ মুসলিম"
        HadithBook.ABU_DAWUD -> "সুনান আবু দাউদ"
        HadithBook.TIRMIDHI -> "জামে তিরমিযী"
        HadithBook.NASAI -> "সুনান নাসাঈ"
        HadithBook.IBN_MAJAH -> "সুনান ইবনু মাজাহ"
        HadithBook.AHMAD -> "মুসনাদ আহমাদ"
    }
