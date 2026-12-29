package dev.sadakat.qiraat.shared.presentation.hadith

import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage

/** A hadith to send to someone: whole, with who narrated it, its grade, and where it can be looked up. */
internal fun hadithShareText(hadith: Hadith, language: HadithLanguage): String = listOf(
    hadith.arabic,
    hadith.meaning,
    "${hadith.attribution} · ${hadith.grade}",
    "https://hadeethenc.com/${language.code}/browse/hadith/${hadith.id}",
).joinToString("\n\n")
