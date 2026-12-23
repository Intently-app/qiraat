package dev.sadakat.qiraat.core.domain.hifz

/** What a day of a plan asks for; ayahs by global number. */
data class HifzDay(
    /** To recite from memory again, the ones not recited for longest first. */
    val review: List<Int>,
    /** To learn, in the plan's order. */
    val new: List<Int>,
    /** Done today already: revised, and learnt. */
    val reviewed: Int,
    val learned: Int,
    /** Of the whole goal: begun, and holding for weeks. */
    val begun: Int,
    val solid: Int,
    val goal: Int,
) {
    val left: Int get() = review.size + new.size
    val done: Int get() = reviewed + learned
    val isDone: Boolean get() = left == 0

    /** Every ayah of the goal has been learnt; from here on it is revision. */
    val isGoalLearned: Boolean get() = begun == goal
}

/**
 * When a memorised ayah comes back: the day after it is learnt, then after longer and longer breaks for as
 * long as it is recited without a slip. A slip brings it back the next day, and two breaks shorter. Pure.
 */
object HifzSchedule {

    /** The break in days after each step's recitation without a slip. */
    private val BREAKS = listOf(1, 3, 7, 14, 30, 60, 120)

    /** From this step on an ayah has held over a break of two weeks. */
    private const val SOLID_STEP = 4

    private const val SLIP_STEPS = 2

    /** The least a day may ask to revise at most, however small the plan. */
    private const val MIN_REVIEW_LIMIT = 40

    /** Room for slips and missed days beside a plan's ordinary revision. */
    private const val REVIEW_ROOM = 2

    /**
     * The most a day asks to revise once [begun] ayahs are, at [newPerDay]. After days missed the rest waits
     * its turn, and nothing new is begun until it has come: catching up is a few fuller days, not one
     * impossible one. Without a slip a day brings back one day's ayahs per break, and the ayahs that hold
     * once in the longest; twice that lets a plan end on time also with one slip in five.
     */
    fun reviewLimit(newPerDay: Int, begun: Int): Int =
        (REVIEW_ROOM * (newPerDay * BREAKS.size + begun / BREAKS.last())).coerceAtLeast(MIN_REVIEW_LIMIT)

    /** [plan] once [ayah] was recited [today] and marked. */
    fun marked(plan: HifzPlan, ayah: Int, mark: HifzMark, today: Long): HifzPlan {
        val before = plan.records[ayah]
        val record = when {
            before == null -> HifzRecord(ayah, 0, learnedDay = today, reviewedDay = today, dueDay = today + BREAKS[0])

            // One slip a day counts, also when phone and watch both noted it.
            before.reviewedDay == today && before.dueDay == today + BREAKS[0] -> before

            mark == HifzMark.SHAKY -> before.copy(
                step = (before.step - SLIP_STEPS).coerceAtLeast(0),
                reviewedDay = today,
                dueDay = today + BREAKS[0],
            )

            // Said again on the day it slipped, or was learnt: that is practice, tomorrow will tell.
            before.reviewedDay == today -> before

            else -> {
                val step = (before.step + 1).coerceAtMost(BREAKS.lastIndex)
                before.copy(step = step, reviewedDay = today, dueDay = today + BREAKS[step])
            }
        }
        return plan.copy(records = plan.records + (ayah to record))
    }

    /** What [today] still asks for, and what was done of it. */
    fun day(plan: HifzPlan, today: Long): HifzDay {
        val order = plan.order
        val goal = order.toSet()
        val records = plan.records.values.filter { it.ayah in goal }
        val learned = records.count { it.learnedDay == today }
        val reviewed = records.count { it.reviewedDay == today && it.learnedDay != today }
        val due = records.filter { it.dueDay <= today }
            .sortedWith(compareBy<HifzRecord> { it.reviewedDay }.thenBy { it.ayah })
        val review = due.take((reviewLimit(plan.newPerDay, records.size) - reviewed).coerceAtLeast(0))
        val behind = due.size > review.size
        val new = if (behind) {
            emptyList()
        } else {
            order.filterNot { it in plan.records }.take((plan.newPerDay - learned).coerceAtLeast(0))
        }
        return HifzDay(
            review = review.map { it.ayah },
            new = new,
            reviewed = reviewed,
            learned = learned,
            begun = records.size,
            solid = records.count { it.step >= SOLID_STEP },
            goal = order.size,
        )
    }

    /**
     * The most ayahs a day of learning [goalAyahs], [newPerDay] a day, brings back when none slips: a day's
     * ayahs for each break the plan is long enough to reach, and those that hold once in the longest.
     */
    fun mostToRevise(goalAyahs: Int, newPerDay: Int): Int {
        val returns = BREAKS.runningReduce(Int::plus)
        val days = daysToLearn(goalAyahs, newPerDay)
        val holding = (goalAyahs - newPerDay * returns.last()).coerceAtLeast(0)
        return newPerDay * returns.count { it < days } + holding / BREAKS.last()
    }

    /** How many days [goalAyahs] take to learn, [newPerDay] a day. */
    fun daysToLearn(goalAyahs: Int, newPerDay: Int): Int = (goalAyahs + newPerDay - 1) / newPerDay
}
