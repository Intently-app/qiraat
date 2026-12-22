package dev.sadakat.qiraat.core.domain.rating

/**
 * What decides whether the app may ask for a store rating: on how many days it was used, and when it
 * last asked. Kept on the device; times are epoch milliseconds, null before the first.
 */
data class RatingMemory(val daysUsed: Int = 0, val lastDayAtMs: Long? = null, val lastAskedAtMs: Long? = null) {

    /**
     * The app is in use at [nowMs]. A new day of use counts a full day after the last one that did, so
     * two uses around midnight are one day in any time zone.
     */
    fun used(nowMs: Long): RatingMemory =
        if (elapsed(lastDayAtMs, nowMs, DAY_MS)) copy(daysUsed = daysUsed + 1, lastDayAtMs = nowMs) else this

    /** From the third day of use, and [ASK_AGAIN_DAYS] days after the last time. The stores limit it further. */
    fun mayAsk(nowMs: Long): Boolean =
        daysUsed >= DAYS_BEFORE_ASKING && elapsed(lastAskedAtMs, nowMs, ASK_AGAIN_DAYS * DAY_MS)

    /** The app asked at [nowMs]. */
    fun asked(nowMs: Long): RatingMemory = copy(lastAskedAtMs = nowMs)

    /** A clock set back since [sinceMs] is no reason to count or ask: the wait goes on. */
    private fun elapsed(sinceMs: Long?, nowMs: Long, waitMs: Long) = sinceMs == null || nowMs - sinceMs >= waitMs

    companion object {
        const val DAYS_BEFORE_ASKING = 3
        const val ASK_AGAIN_DAYS = 120
        private const val DAY_MS = 86_400_000L
    }
}
