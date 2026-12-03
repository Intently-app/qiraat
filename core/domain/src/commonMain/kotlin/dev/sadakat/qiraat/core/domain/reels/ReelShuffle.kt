package dev.sadakat.qiraat.core.domain.reels

import kotlin.math.ln
import kotlin.random.Random

/**
 * Where the user is in Reels: the shuffled [order] of the passages (indexes into
 * [ReelPassages.all]) and how far through it they are. Every passage comes once per round; the
 * next round is shuffled afresh.
 */
data class ReelQueue(val order: List<Int>, val position: Int = 0, val round: Int = 1) {

    /** The passage at [offset] from the current one, or null past the end of the round. */
    fun passageAt(offset: Int, passages: List<ReelPassage> = ReelPassages.all): ReelPassage? =
        order.getOrNull(position + offset)?.let(passages::getOrNull)

    /** Whether [passages] is the table this order was shuffled from (a new app version may change it). */
    fun fits(passages: List<ReelPassage> = ReelPassages.all): Boolean =
        order.size == passages.size && order.all { it in passages.indices }

    /** The order and position as text, for the settings store: `round;position;i,j,k…`. */
    fun encode(): String = "$round;$position;${order.joinToString(",")}"

    companion object {
        private const val PARTS = 3

        /** The inverse of [encode]; null for anything else. */
        fun decode(text: String): ReelQueue? {
            val parts = text.split(';').takeIf { it.size == PARTS } ?: return null
            val round = parts[0].toIntOrNull()
            val position = parts[1].toIntOrNull()
            val order = parts[2].split(',').map { it.toIntOrNull() }
            if (round == null || position == null || order.any { it == null }) return null
            return ReelQueue(order.filterNotNull(), position, round).takeIf { position in 0..order.size }
        }
    }
}

/**
 * Shuffles Reels' passages: a weighted shuffle without repeats (Efraimidis and Spirakis' method),
 * so a passage of weight 2 tends to come earlier than one of weight 1 but every one comes once a
 * round. Passages the user has not heard yet weigh [UNHEARD_BOOST] times more, and no two passages
 * of the same surah come back to back where that can be helped.
 */
object ReelShuffle {

    const val UNHEARD_BOOST = 1.5f

    /** A new round's order of [passages]; [isHeard] says whether the user has heard a passage. */
    fun shuffle(passages: List<ReelPassage>, isHeard: (ReelPassage) -> Boolean, random: Random): List<Int> {
        val keyed = passages.mapIndexed { index, passage ->
            val weight = passage.weight * if (isHeard(passage)) 1f else UNHEARD_BOOST
            // u^(1/w), compared through its log: -ln(u)/w, smaller first.
            val u = random.nextDouble().coerceAtLeast(Double.MIN_VALUE)
            index to -ln(u) / weight
        }
        return spreadSurahs(keyed.sortedBy { it.second }.map { it.first }, passages)
    }

    /** The queue after [queue] when its round is over: a new round, shuffled afresh. */
    fun nextRound(
        queue: ReelQueue,
        passages: List<ReelPassage>,
        isHeard: (ReelPassage) -> Boolean,
        random: Random,
    ): ReelQueue = ReelQueue(shuffle(passages, isHeard, random), position = 0, round = queue.round + 1)

    /**
     * Moves a passage that would follow one of the same surah a few places later, so the feed keeps
     * changing scene. Keeps every passage exactly once.
     */
    internal fun spreadSurahs(order: List<Int>, passages: List<ReelPassage>): List<Int> {
        val out = order.toMutableList()
        for (i in 1 until out.size) {
            val before = passages[out[i - 1]].surah
            val swap = (i + 1 until minOf(out.size, i + LOOK_AHEAD))
                .firstOrNull { j -> passages[out[j]].surah != before }
                ?.takeIf { passages[out[i]].surah == before }
            if (swap != null) out[i] = out[swap].also { out[swap] = out[i] }
        }
        return out
    }

    private const val LOOK_AHEAD = 8
}
