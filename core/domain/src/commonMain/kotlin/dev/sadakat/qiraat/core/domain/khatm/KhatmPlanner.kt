package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.repository.ListeningCounts
import kotlin.math.ceil

/**
 * Splits a plan into days by listening time, and says where it stands. Each day's share is what is
 * still unheard, divided by the days left: a missed day spreads over the rest, and a day that ran ahead
 * makes the rest shorter. Pure.
 *
 * [ayahMs] is how long each ayah takes to hear, by global ayah - 1.
 */
class KhatmPlanner(private val ayahMs: List<Long>) {

    init {
        require(ayahMs.size == QuranMeta.TOTAL_AYAHS) { "Expected every ayah's length, got ${ayahMs.size}" }
    }

    /** A new plan from [today], with nothing of it heard yet. */
    fun start(goal: KhatmGoal, days: Int, counts: ListeningCounts, today: Long, nowMs: Long): KhatmPlan {
        val heardBefore = (1..QuranMeta.TOTAL_AYAHS).map(counts::count)
        return portioned(KhatmPlan(goal, days, today, nowMs, heardBefore), counts, today)
    }

    /**
     * [plan] changed to [goal], to be done [days] days from [today]. What it has heard stays heard, also
     * where the new goal overlaps the old one.
     */
    fun change(plan: KhatmPlan, goal: KhatmGoal, days: Int, counts: ListeningCounts, today: Long): KhatmPlan =
        portioned(KhatmPlan(goal, days, today, plan.startedAtMs, plan.heardBefore), counts, today)

    /** [plan] after the listening history was forgotten: nothing had been heard before it, or since. */
    fun forgotten(plan: KhatmPlan, today: Long, resetAtMs: Long): KhatmPlan = portioned(
        KhatmPlan(plan.goal, plan.days, plan.startDay, resetAtMs),
        ListeningCounts.EMPTY,
        today,
    )

    /** [plan] with [today]'s share: the one it has if it is today's, else a new one. */
    fun portioned(plan: KhatmPlan, counts: ListeningCounts, today: Long): KhatmPlan {
        if (plan.portion?.day == today) return plan
        val unheard = plan.goal.ayahs.filterNot { plan.hasHeard(it, counts) }
        if (unheard.isEmpty()) return plan.with(null)
        val share = unheard.sumOf(::lengthOf).toDouble() / daysLeft(plan, unheard, today)
        var sum = 0L
        // The ayah that crosses the share is in when most of it lies within; the first always is.
        val count = unheard.indexOfFirst { ayah ->
            val middle = sum + lengthOf(ayah) / 2
            sum += lengthOf(ayah)
            middle > share
        }
        val last = if (count < 0) unheard.last() else unheard[(count - 1).coerceAtLeast(0)]
        return plan.with(KhatmPortion(today, unheard.first(), last))
    }

    /** Where [plan] stands; its share must be [today]'s ([portioned]). */
    fun status(plan: KhatmPlan, counts: ListeningCounts, today: Long): KhatmStatus {
        val goal = plan.goal.ayahs
        val portion = plan.portion?.takeUnless { goal.all { ayah -> plan.hasHeard(ayah, counts) } }
        val share = portion?.let { p -> goal.filter { it in p.from..p.to } }.orEmpty()
        return KhatmStatus(
            day = (today - plan.startDay + 1).toInt().coerceAtLeast(1),
            days = plan.days,
            first = portion?.let { QuranMeta.ayahRef(it.from) },
            last = portion?.let { QuranMeta.ayahRef(it.to) },
            portionHeard = heardShare(share, plan, counts),
            portionLeftMs = share.filterNot { plan.hasHeard(it, counts) }.sumOf(::lengthOf),
            goalHeard = heardShare(goal, plan, counts),
            left = pieces(share.dropWhile { plan.hasHeard(it, counts) }),
        )
    }

    /** How long a day of [goal] in [days] days takes to hear. */
    fun dailyMs(goal: KhatmGoal, days: Int): Long = goal.ayahs.sumOf(::lengthOf) / days

    private fun lengthOf(ayah: Int): Long = ayahMs[ayah - 1]

    private fun KhatmPlan.hasHeard(ayah: Int, counts: ListeningCounts): Boolean =
        counts.count(ayah) > (heardBefore.getOrNull(ayah - 1) ?: 0)

    private fun heardShare(ayahs: List<Int>, plan: KhatmPlan, counts: ListeningCounts): Float {
        val all = ayahs.sumOf(::lengthOf)
        val heard = ayahs.filter { plan.hasHeard(it, counts) }.sumOf(::lengthOf)
        return if (all == 0L) 1f else (heard.toDouble() / all).toFloat()
    }

    /** Today included. Past the last day, as many as the rest takes at the pace first planned. */
    private fun daysLeft(plan: KhatmPlan, unheard: List<Int>, today: Long): Long {
        val planned = plan.startDay + plan.days - today
        if (planned > 0) return minOf(planned, plan.days.toLong())
        val pace = dailyMs(plan.goal, plan.days).coerceAtLeast(1)
        return ceil(unheard.sumOf(::lengthOf).toDouble() / pace).toLong().coerceAtLeast(1)
    }

    /** [ayahs] as runs within one surah. */
    private fun pieces(ayahs: List<Int>): List<KhatmPiece> = buildList {
        for (ref in ayahs.map(QuranMeta::ayahRef)) {
            val last = lastOrNull()
            if (last != null && last.surah == ref.surah) {
                this[lastIndex] = last.copy(to = ref.ayah)
            } else {
                val opens = ref.ayah == 1 && QuranMeta.hasBasmalaPrefix(ref.surah)
                add(KhatmPiece(ref.surah, if (opens) 0 else ref.ayah, ref.ayah))
            }
        }
    }
}
