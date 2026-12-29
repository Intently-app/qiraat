package dev.sadakat.qiraat.core.data.hadith

import dev.sadakat.qiraat.core.data.logInfo
import dev.sadakat.qiraat.core.data.translation.HttpText
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.IOException
import okio.Path

/**
 * The hadith of HadeethEnc.com, asked for one screen at a time through its public API. Each answer is kept as it
 * was sent, so the text stays exactly the publisher's and opens again without a network. After [FRESH_FOR_MS] it
 * is asked for once more, so corrections arrive.
 *
 * On disk: `<directory>/<language>/<topics, topic-5 or hadith-3336>.json`.
 */
class HadeethEncLibrary(
    private val http: HttpText,
    private val files: FileSystem,
    private val directory: Path,
    private val now: () -> Long,
    private val io: CoroutineDispatcher,
) : HadithLibrary {

    override suspend fun topics(language: HadithLanguage): List<HadithTopic>? =
        answer(language, "topics", "categories/list/?language=${language.code}", HadeethEncParser::topics)

    override suspend fun titles(language: HadithLanguage, topic: Int): List<HadithTitle>? = answer(
        language,
        "topic-$topic",
        "hadeeths/list/?language=${language.code}&category_id=$topic&page=1&per_page=$WHOLE_TOPIC",
        HadeethEncParser::titles,
    )

    override suspend fun hadith(language: HadithLanguage, id: Int): Hadith? =
        answer(language, "hadith-$id", "hadeeths/one/?language=${language.code}&id=$id") {
            HadeethEncParser.hadith(it, id)
        }

    /** The kept answer while it is fresh, then a new one, and without a network the kept one after all. */
    private suspend fun <T> answer(language: HadithLanguage, name: String, question: String, read: (String) -> T): T? =
        withContext(io) {
            val file = directory / language.code / "$name.json"
            val kept = kept(file, read)
            if (kept != null && isFresh(file)) return@withContext kept
            try {
                val answer = http.get("$API/$question")
                read(answer).also { keep(file, answer) }
            } catch (e: IOException) {
                logInfo(TAG, "Could not get $name", e)
                kept
            } catch (e: IllegalArgumentException) {
                logInfo(TAG, "Unexpected answer for $name", e)
                kept
            }
        }

    private fun <T> kept(file: Path, read: (String) -> T): T? = try {
        read(files.read(file) { readUtf8() })
    } catch (_: IOException) {
        null
    } catch (e: IllegalArgumentException) {
        logInfo(TAG, "Damaged file ${file.name}", e)
        null
    }

    private fun isFresh(file: Path): Boolean {
        val written = files.metadataOrNull(file)?.lastModifiedAtMillis ?: return false
        return now() - written < FRESH_FOR_MS
    }

    /** Whole or not at all, also when the app is killed while writing. */
    private fun keep(file: Path, answer: String) = try {
        val folder = file.parent!!
        files.createDirectories(folder)
        val part = folder / "${file.name}.part"
        files.write(part) { writeUtf8(answer) }
        files.atomicMove(part, file)
    } catch (e: IOException) {
        // No room: it is shown all the same, and asked for again next time.
        logInfo(TAG, "Could not keep ${file.name}", e)
    }

    private companion object {
        const val TAG = "Hadith"
        const val API = "https://hadeethenc.com/api/v1"

        /** More than any topic has, so that one answer brings it whole. */
        const val WHOLE_TOPIC = 5000
        const val FRESH_FOR_MS = 14L * 24 * 60 * 60 * 1000
    }
}
