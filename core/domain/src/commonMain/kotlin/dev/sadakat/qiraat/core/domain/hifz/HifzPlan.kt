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
 * forward. [records] holds every ayah begun, by global number. [startedAt], when it was made, tells it from
 * another plan: only copies of the same one are merged.
 */
data class HifzPlan(
    val goal: KhatmGoal,
    val newPerDay: Int,
    val repeats: Int,
    val lastSurahFirst: Boolean,
    val records: Map<Int, HifzRecord> = emptyMap(),
    val startedAt: Long = 0,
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

    /**
     * This plan with what [other], the same plan on the listener's other device, knows better: for each ayah
     * the later recitation counts, and of two on one day the one that brings it back sooner. In whichever
     * order copies are merged, and however often, they come out the same.
     */
    fun mergedWith(other: HifzPlan): HifzPlan {
        if (other.startedAt != startedAt) return this
        val merged = (records.values + other.records.values).groupBy { it.ayah }.mapValues { (_, copies) ->
            copies.maxWith(LATER).copy(learnedDay = copies.minOf { it.learnedDay })
        }
        return copy(records = merged)
    }

    /** The plan as text, for the settings store and the watch. */
    fun encode(): String = listOf(
        goal.encode(),
        newPerDay.toString(),
        repeats.toString(),
        if (lastSurahFirst) "1" else "0",
        records.values.sortedBy { it.ayah }.joinToString(",") { record ->
            record.run { "$ayah:$step:$learnedDay:$reviewedDay:$dueDay" }
        },
        startedAt.toString(),
    ).joinToString(";")

    companion object {
        val NEW_PER_DAY = 1..20
        val REPEATS = 1..20
        private const val PARTS = 6
        private const val STARTED_AT = 5
        private const val RECORD_PARTS = 5

        private val LATER =
            compareBy<HifzRecord> { it.reviewedDay }.thenByDescending { it.dueDay }.thenByDescending { it.step }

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
                    startedAt = parts[STARTED_AT].toLong(),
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
