package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary

private val UNKNOWN_IDS = listOf(10, 11, 12, 13)

/**
 * Hadith in memory: two wide topics, a narrower one in the second, and a hadith for every title. Its texts are
 * placeholders, never made-up hadith. Without a network ([online] false) it has nothing. The four [ids] are known to no
 * collection unless a test gives ones that are.
 */
class FakeHadithLibrary(var online: Boolean = true, private val ids: List<Int> = UNKNOWN_IDS) : HadithLibrary {

    /** What isn't graded authentic, by its number. */
    val weaker = mutableSetOf<Int>()

    /** What can't be had now, by its number, though there is a network. */
    val missing = mutableSetOf<Int>()

    /** Every question asked, in order. */
    val asked = mutableListOf<String>()

    private val topics = listOf(
        HadithTopic(1, "First topic", 2, parent = null),
        HadithTopic(5, "Second topic", 3, parent = null),
        HadithTopic(51, "Narrower topic", 1, parent = 5),
    )
    private val inTopic = mapOf(1 to ids.take(2), 5 to ids.drop(1), 51 to ids.takeLast(1))

    private fun <T> answer(question: String, value: T): T? {
        asked += question
        return value.takeIf { online }
    }

    override suspend fun topics(language: HadithLanguage): List<HadithTopic>? =
        answer("${language.code} topics", topics)

    override suspend fun titles(language: HadithLanguage, topic: Int): List<HadithTitle>? = answer(
        "${language.code} titles $topic",
        inTopic.getValue(topic).map { HadithTitle(it, "Title $it") },
    )

    override suspend fun hadith(language: HadithLanguage, id: Int): Hadith? = answer(
        "${language.code} hadith $id",
        Hadith(
            id = id,
            title = "Title $id",
            arabic = "النص $id",
            meaning = "Meaning $id",
            attribution = "Attribution",
            grade = if (id in weaker) "Good" else "Authentic",
            gradeArabic = if (id in weaker) "حسن" else "صحيح",
            explanation = "Explanation $id",
            lessons = listOf("Lesson $id"),
        ),
    ).takeIf { id !in missing }
}
