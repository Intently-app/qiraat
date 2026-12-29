package dev.sadakat.qiraat.core.domain.hadith

/** Which hadith a day shows: another one every day, the same on every phone. */
object HadithOfTheDay {

    /** The topic it is chosen from: virtues and manners. */
    const val TOPIC = 5

    /** How many of [candidates] to try before the day goes without one. */
    const val TRIES = 5

    /**
     * The hadith to try for [day], in days since 1970, in this order: the first the source grades authentic is
     * shown. Days that follow each other are far apart in the list, so its neighbours, often on one subject,
     * don't come one after the other.
     */
    fun candidates(titles: List<HadithTitle>, day: Long): List<HadithTitle> {
        if (titles.isEmpty()) return emptyList()
        val inOrder = titles.sortedBy { it.id }
        return List(minOf(TRIES, inOrder.size)) { inOrder[((day * STRIDE + it) % inOrder.size).toInt()] }
    }

    /** A prime far from a divisor of any list here, so every hadith has its turn. */
    private const val STRIDE = 397L
}
