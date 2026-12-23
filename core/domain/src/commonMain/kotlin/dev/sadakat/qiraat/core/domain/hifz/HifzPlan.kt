package dev.sadakat.qiraat.core.domain.hifz

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.model.QuranMeta

/** How an ayah went when it was recited from memory. */
enum class HifzMark { SOLID, SHAKY }

/**
 * An ayah being memorised, by its global number: [step] says how well it holds (see [HifzSchedule]), and it
 * comes back for revision on [dueDay]. Days are the phone's own, as days since 1970.
 */
data class HifzRecord(val ayah: Int, val step: Int, val learnedDay: Long, val reviewedDay: Long, val dueDay: Long)

/**
 * Memorising [goal], [newPerDay] ayahs a day, each heard [repeats] times. With [lastSurahFirst] the goal's
 * surahs are taken from its end, as most begin the last juz with An-Nas; the ayahs of a surah always run
 * forward. [records] holds every ayah begun, by global number.
 */
data class HifzPlan(
    val goal: KhatmGoal,
    val newPerDay: Int,
    val repeats: Int,
    val lastSurahFirst: Boolean,
    val records: Map<Int, HifzRecord> = emptyMap(),
) {
    init {
        require(newPerDay in NEW_PER_DAY) { "Bad new ayahs per day $newPerDay" }
        require(repeats in REPEATS) { "Bad repeats $repeats" }
    }

    /** The goal's global ayahs in the order they are learnt. */
    val order: List<Int>
        get() = if (!lastSurahFirst) {
            goal.ayahs
        } else {
            goal.ayahs.groupBy {
                QuranMeta.ayahRef(it).surah
            }.entries.sortedByDescending { it.key }.flatMap { it.value }
        }

    /** The plan as text, for the settings store. */
    fun encode(): String = listOf(
        goal.encode(),
        newPerDay.toString(),
        repeats.toString(),
        if (lastSurahFirst) "1" else "0",
        records.values.sortedBy { it.ayah }.joinToString(",") { record ->
            record.run { "$ayah:$step:$learnedDay:$reviewedDay:$dueDay" }
        },
    ).joinToString(";")

    companion object {
        val NEW_PER_DAY = 1..20
        val REPEATS = 1..20
        private const val PARTS = 5
        private const val RECORD_PARTS = 5

        /** The inverse of [encode]; null for anything else. */
        fun decode(text: String): HifzPlan? {
            val parts = text.split(';').takeIf { it.size == PARTS } ?: return null
            // Everything malformed (a number, a range, a goal) throws one kind of exception.
            return try {
                HifzPlan(
                    goal = KhatmGoal.decode(parts[0]),
                    newPerDay = parts[1].toInt(),
                    repeats = parts[2].toInt(),
                    lastSurahFirst = parts[3] == "1",
                    records = parts[4].split(',').filter { it.isNotEmpty() }.map(::recordOf).associateBy { it.ayah },
                )
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun recordOf(text: String): HifzRecord {
            val numbers = text.split(':').map { it.toLong() }
            require(numbers.size == RECORD_PARTS && numbers[0] in 1..QuranMeta.TOTAL_AYAHS) { "Bad record $text" }
            return HifzRecord(
                ayah = numbers[0].toInt(),
                step = numbers[1].toInt(),
                learnedDay = numbers[2],
                reviewedDay = numbers[3],
                dueDay = numbers[4],
            )
        }
    }
}
