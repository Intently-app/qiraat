package dev.sadakat.qiraat.core.domain.khatm

import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.ListeningCounts
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlin.coroutines.CoroutineContext

/** A [plan] where it stands today. */
class KhatmStanding(
    val plan: KhatmPlan,
    val status: KhatmStatus,
    private val planner: KhatmPlanner,
    private val counts: ListeningCounts,
    /** Today, as days since 1970. */
    val today: Long,
) {
    /** Where it will stand [days] days from now if nothing more is heard before then. */
    fun inDays(days: Int): KhatmStatus {
        val day = today + days
        return planner.status(planner.portioned(plan, counts, day), counts, day)
    }
}

/** Follows the one plan there is: against what has been heard, the recitation chosen and the day it is. */
@OptIn(ExperimentalCoroutinesApi::class)
class KhatmTracker(
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val timings: AudioTimings,
    private val today: () -> Long,
    private val background: CoroutineContext,
) {
    /** The lengths of the recordings that play: a day is so much listening in the chosen recitation. */
    private val planner: Flow<KhatmPlanner> = combine(settings.mode, settings.voices) { mode, voices ->
        mode.tracks(voices)
    }.distinctUntilChanged().mapLatest { tracks -> KhatmPlanner(lengths(tracks)) }.flowOn(background)

    /** Today, noticed within a minute of midnight. */
    private val day: Flow<Long> = flow {
        while (true) {
            emit(today())
            delay(DAY_CHECK_MS)
        }
    }.distinctUntilChanged()

    private data class Heard(val counts: ListeningCounts, val lastResetAt: Long)

    private val heard = combine(history.counts, history.lastResetAt, ::Heard)

    /** The plan as it stands, null without one; a new day's share is stored as soon as it is known. */
    val standing: Flow<KhatmStanding?> =
        combine(settings.khatmPlan, heard, planner, day) { stored, heard, planner, _ ->
            if (stored == null) return@combine null
            // Not the day last noticed: another tracker may have noticed the next one, and stored its share.
            val day = today()
            val current = if (heard.lastResetAt > stored.startedAtMs) {
                planner.forgotten(stored, day, heard.lastResetAt)
            } else {
                planner.portioned(stored, heard.counts, day)
            }
            if (current != stored) settings.setKhatmPlan(current)
            KhatmStanding(current, planner.status(current, heard.counts, day), planner, heard.counts, day)
        }.flowOn(background)

    /** How long a day would take, for a plan being made. */
    fun dailyMs(goal: KhatmGoal, days: Int): Flow<Long> = planner.map { it.dailyMs(goal, days) }.flowOn(background)

    /** Starts a plan at [nowMs], or changes the one being heard: to be done [days] days from today. */
    suspend fun save(goal: KhatmGoal, days: Int, nowMs: Long) {
        val planner = planner.first()
        val counts = history.counts.first()
        val plan = settings.khatmPlan.first()
        settings.setKhatmPlan(
            // A plan heard to its end is not changed but begun again.
            if (plan == null || planner.status(plan, counts, today()).isGoalHeard) {
                planner.start(goal, days, counts, today(), nowMs)
            } else {
                planner.change(plan, goal, days, counts, today())
            },
        )
    }

    private suspend fun lengths(tracks: List<Track>): List<Long> = (1..QuranMeta.TOTAL_AYAHS).map { ayah ->
        tracks.filter { QuranAudioUrls.hasOwnFile(it, ayah) }
            .sumOf { timings.durationMs(QuranAudioUrls.verse(it, ayah).id) ?: UNKNOWN_MS }
    }

    private companion object {
        const val DAY_CHECK_MS = 60_000L

        /** A recording whose length isn't known counts as an ordinary ayah. */
        const val UNKNOWN_MS = 15_000L
    }
}
