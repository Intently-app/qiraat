package dev.sadakat.qiraat.core.domain.khatm

/**
 * Hearing [goal] in [days] days from [startDay]. Days are the phone's own, as days since 1970.
 * [heardBefore] is how often each ayah had been heard when the plan began, by global ayah - 1: an ayah
 * counts for the plan once it has been heard more often than that. [portion] is the last day's share,
 * kept so that it stays the same all day while it is being heard.
 */
class KhatmPlan(
    val goal: KhatmGoal,
    val days: Int,
    val startDay: Long,
    val startedAtMs: Long,
    val heardBefore: List<Int> = emptyList(),
    val portion: KhatmPortion? = null,
) {
    init {
        require(days in 1..MAX_DAYS) { "Bad number of days $days" }
    }

    fun with(portion: KhatmPortion?): KhatmPlan = KhatmPlan(goal, days, startDay, startedAtMs, heardBefore, portion)

    override fun equals(other: Any?): Boolean = other is KhatmPlan && encode() == other.encode()

    override fun hashCode(): Int = encode().hashCode()

    override fun toString(): String = "KhatmPlan($goal, $days days from $startDay, $portion)"

    /** The plan as text, for the settings store. */
    fun encode(): String = listOf(
        when (goal) {
            KhatmGoal.WholeQuran -> "quran"
            is KhatmGoal.JuzRange -> "juz:${goal.from}-${goal.to}"
            is KhatmGoal.Surahs -> "surahs:" + goal.numbers.sorted().joinToString(",")
        },
        days.toString(),
        startDay.toString(),
        startedAtMs.toString(),
        portion?.run { "$day,$from,$to" }.orEmpty(),
        runs(heardBefore),
    ).joinToString(";")

    companion object {
        const val MAX_DAYS = 365
        private const val PARTS = 6
        private const val PORTION_PARTS = 3

        /** The inverse of [encode]; null for anything else. */
        fun decode(text: String): KhatmPlan? {
            val parts = text.split(';').takeIf { it.size == PARTS } ?: return null
            // Everything malformed (a number, a range, a goal) throws one kind of exception.
            return try {
                KhatmPlan(
                    goal = goalOf(parts[0]),
                    days = parts[1].toInt(),
                    startDay = parts[2].toLong(),
                    startedAtMs = parts[3].toLong(),
                    portion = parts[4].takeIf { it.isNotEmpty() }?.split(',')?.let { numbers ->
                        require(numbers.size == PORTION_PARTS) { "Bad portion $numbers" }
                        KhatmPortion(numbers[0].toLong(), numbers[1].toInt(), numbers[2].toInt())
                    },
                    heardBefore = parts[5].split(',').filter { it.isNotEmpty() }.flatMap { run ->
                        val (count, times) = run.split('x').map { it.toInt() }.also { require(it.size == 2) }
                        List(times) { count }
                    },
                )
            } catch (_: IllegalArgumentException) {
                null
            }
        }

        private fun goalOf(text: String): KhatmGoal = when {
            text == "quran" -> KhatmGoal.WholeQuran

            text.startsWith("juz:") -> text.removePrefix("juz:").split('-').map { it.toInt() }
                .let { KhatmGoal.JuzRange(it.first(), it.last()) }

            else -> KhatmGoal.Surahs(text.removePrefix("surahs:").split(',').map { it.toInt() }.toSet())
        }

        /** `0,0,0,2` as `0x3,2x1`: most of the Quran was heard equally often. */
        private fun runs(counts: List<Int>): String = buildList<IntArray> {
            for (count in counts) {
                val last = lastOrNull()
                if (last != null && last[0] == count) last[1]++ else add(intArrayOf(count, 1))
            }
        }.joinToString(",") { (count, times) -> "${count}x$times" }
    }
}

/** One [day]'s share of a plan: the goal's ayahs from global ayah [from] to [to]. */
data class KhatmPortion(val day: Long, val from: Int, val to: Int) {
    init {
        require(from in 1..to) { "Bad portion $from-$to" }
    }
}
