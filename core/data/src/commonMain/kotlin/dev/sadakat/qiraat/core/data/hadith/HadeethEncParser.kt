package dev.sadakat.qiraat.core.data.hadith

import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Reads HadeethEnc.com's answers. Anything unexpected is an [IllegalArgumentException]. */
internal object HadeethEncParser {

    @Serializable
    private data class Topic(
        val id: String,
        val title: String,
        @SerialName("hadeeths_count") val count: String,
        @SerialName("parent_id") val parent: String? = null,
    )

    @Serializable
    private data class Listing(val data: List<Title>)

    @Serializable
    private data class Title(val id: String, val title: String)

    @Serializable
    private data class Answer(
        val id: String,
        val title: String,
        val hadeeth: String,
        val attribution: String,
        val grade: String,
        val explanation: String? = null,
        val hints: List<String>? = null,
        @SerialName("hadeeth_ar") val arabic: String,
        @SerialName("grade_ar") val gradeArabic: String,
    )

    private val json = Json { ignoreUnknownKeys = true }

    fun topics(answer: String): List<HadithTopic> = some(json.decodeFromString<List<Topic>>(answer)).map {
        HadithTopic(it.id.toInt(), text(it.title, "title"), it.count.toInt(), it.parent?.toInt())
    }

    fun titles(answer: String): List<HadithTitle> = some(json.decodeFromString<Listing>(answer).data).map {
        HadithTitle(it.id.toInt(), text(it.title, "title"))
    }

    fun hadith(answer: String, id: Int): Hadith {
        val it = json.decodeFromString<Answer>(answer)
        require(it.id.toInt() == id) { "Asked for $id, got ${it.id}" }
        return Hadith(
            id = id,
            title = text(it.title, "title"),
            arabic = text(it.arabic, "Arabic"),
            meaning = text(it.hadeeth, "meaning"),
            attribution = text(it.attribution, "attribution"),
            grade = text(it.grade, "grade"),
            gradeArabic = text(it.gradeArabic, "Arabic grade"),
            explanation = it.explanation?.trim()?.takeIf(String::isNotEmpty),
            lessons = it.hints.orEmpty().map(String::trim).filter(String::isNotEmpty),
        )
    }

    /** Every list here has something in it: an empty one is a fault at the source, not to be kept over a good one. */
    private fun <T> some(list: List<T>) = list.also { require(it.isNotEmpty()) { "An empty list" } }

    /** [value] without the white space around it. A hadith without its grade or attribution isn't shown at all. */
    private fun text(value: String, what: String) = value.trim().also { require(it.isNotEmpty()) { "No $what" } }
}
