package dev.sadakat.qiraat.core.domain.hifz

import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlin.coroutines.CoroutineContext

/** A [plan] and what [today] asks of it. */
data class HifzStanding(val plan: HifzPlan, val today: Long, val day: HifzDay)

/** Follows the one memorising plan there is, and changes it. */
class HifzTracker(
    private val settings: QuranSettings,
    /** Today where the phone is, as days since 1970. */
    private val today: () -> Long,
    private val background: CoroutineContext,
) {
    /** Noticed within a minute of midnight. */
    private val day: Flow<Long> = flow {
        while (true) {
            emit(today())
            delay(DAY_CHECK_MS)
        }
    }.distinctUntilChanged()

    /** The plan as it stands today; null without one. */
    val standing: Flow<HifzStanding?> = combine(settings.hifzPlan, day) { plan, day ->
        plan?.let { HifzStanding(it, day, HifzSchedule.day(it, day)) }
    }.flowOn(background)

    /** Starts a plan [nowMs], or changes the one there is: what was memorised stays, also outside the new goal. */
    suspend fun save(goal: KhatmGoal, newPerDay: Int, repeats: Int, lastSurahFirst: Boolean, nowMs: Long) =
        settings.updateHifzPlan { old ->
            HifzPlan(
                goal,
                newPerDay,
                repeats,
                lastSurahFirst,
                old?.records.orEmpty(),
                startedAt = old?.startedAt ?: nowMs,
            )
        }

    /** Notes how [ayah] (by global number) went just now. */
    suspend fun mark(ayah: Int, mark: HifzMark) {
        val day = today()
        settings.updateHifzPlan { plan -> plan?.let { HifzSchedule.marked(it, ayah, mark, day) } }
    }

    suspend fun end() = settings.updateHifzPlan { null }

    private companion object {
        const val DAY_CHECK_MS = 60_000L
    }
}
