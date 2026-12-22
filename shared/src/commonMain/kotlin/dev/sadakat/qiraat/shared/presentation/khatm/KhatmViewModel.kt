package dev.sadakat.qiraat.shared.presentation.khatm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlan
import dev.sadakat.qiraat.core.domain.khatm.KhatmPlanner
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.model.Track
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.AudioTimings
import dev.sadakat.qiraat.core.domain.repository.ListeningCounts
import dev.sadakat.qiraat.core.domain.repository.ListeningHistory
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.CoroutineContext

data class KhatmUiState(
    val isLoading: Boolean = true,
    /** The plan's goal and length, to start the edit from; null without a plan. */
    val goal: KhatmGoal? = null,
    val days: Int = 0,
    val status: KhatmStatus? = null,
    /** Today's share is playing. */
    val isPlaying: Boolean = false,
    val surahs: List<Surah> = emptyList(),
) {
    val hasPlan: Boolean get() = status != null

    fun surahName(number: Int): String = surahs.getOrNull(number - 1)?.nameEnglish.orEmpty()
}

/** The Khatm plan: today's share on Home, playing it, and making, changing or ending the plan. */
@Suppress("LongParameterList") // The ports it reads, each one injected, and the clock.
@OptIn(ExperimentalCoroutinesApi::class)
class KhatmViewModel(
    private val settings: QuranSettings,
    private val history: ListeningHistory,
    private val timings: AudioTimings,
    quranText: QuranText,
    private val player: QuranPlayer,
    private val listening: KhatmListening,
    private val now: () -> Long,
    private val today: () -> Long,
    private val background: CoroutineContext,
) : ViewModel() {

    /** The lengths of the recordings that play: a day is so much listening in the chosen recitation. */
    private val planner: Flow<KhatmPlanner> = combine(settings.mode, settings.banglaVoice) { mode, voice ->
        mode.tracks(voice)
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

    private data class Standing(val plan: KhatmPlan, val status: KhatmStatus)

    /** The plan as it stands; a new day's share is stored as soon as it is known. */
    private val standing: Flow<Standing?> =
        combine(settings.khatmPlan, heard, planner, day) { stored, heard, planner, day ->
            if (stored == null) return@combine null
            val current = if (heard.lastResetAt > stored.startedAtMs) {
                planner.forgotten(stored, day, heard.lastResetAt)
            } else {
                planner.portioned(stored, heard.counts, day)
            }
            if (current != stored) settings.setKhatmPlan(current)
            Standing(current, planner.status(current, heard.counts, day))
        }.flowOn(background)

    private val surahs = flow { emit(quranText.surahs()) }.catch { emit(emptyList()) }

    val uiState: StateFlow<KhatmUiState> =
        combine(standing, surahs, player.nowPlaying) { standing, surahs, playing ->
            KhatmUiState(
                isLoading = false,
                goal = standing?.plan?.goal,
                days = standing?.plan?.days ?: 0,
                status = standing?.status,
                isPlaying = playing?.isPlaying == true && standing?.status?.holds(playing) == true,
                surahs = surahs,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), KhatmUiState())

    /** How long a day would take, for the plan being made. */
    fun dailyMs(goal: KhatmGoal, days: Int): Flow<Long> = planner.map { it.dailyMs(goal, days) }.flowOn(background)

    /** Starts a plan, or changes the one being heard: to be done [days] days from today. */
    fun save(goal: KhatmGoal, days: Int) {
        viewModelScope.launch(background) {
            val planner = planner.first()
            val counts = history.counts.first()
            val plan = settings.khatmPlan.first()
            settings.setKhatmPlan(
                // A plan heard to its end is not changed but begun again.
                if (plan == null || planner.status(plan, counts, today()).isGoalHeard) {
                    planner.start(goal, days, counts, today(), now())
                } else {
                    planner.change(plan, goal, days, counts, today())
                },
            )
        }
    }

    /** Ends the plan; what was heard stays in the listening history. */
    fun end() {
        viewModelScope.launch { settings.setKhatmPlan(null) }
    }

    /** Today's share: pauses it, goes on with it, or starts it where it was left. */
    fun playPause() {
        val status = uiState.value.status ?: return
        val playing = player.nowPlaying.value
        if (playing != null && !playing.ended && status.holds(playing)) {
            player.togglePlayPause()
        } else {
            viewModelScope.launch { listening.play(status.left, settings.mode.first()) }
        }
    }

    private fun KhatmStatus.holds(playing: NowPlaying): Boolean = holds(playing.surah, playing.ayah)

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
