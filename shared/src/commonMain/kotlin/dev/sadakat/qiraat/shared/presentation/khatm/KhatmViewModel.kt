package dev.sadakat.qiraat.shared.presentation.khatm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.khatm.KhatmListening
import dev.sadakat.qiraat.core.domain.khatm.KhatmStatus
import dev.sadakat.qiraat.core.domain.khatm.KhatmTracker
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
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
class KhatmViewModel(
    private val settings: QuranSettings,
    private val tracker: KhatmTracker,
    quranText: QuranText,
    private val player: QuranPlayer,
    private val listening: KhatmListening,
    private val now: () -> Long,
    private val background: CoroutineContext,
) : ViewModel() {

    private val surahs = flow { emit(quranText.surahs()) }.catch { emit(emptyList()) }

    val uiState: StateFlow<KhatmUiState> =
        combine(tracker.standing, surahs, player.nowPlaying) { standing, surahs, playing ->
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
    fun dailyMs(goal: KhatmGoal, days: Int): Flow<Long> = tracker.dailyMs(goal, days)

    /** Starts a plan, or changes the one being heard: to be done [days] days from today. */
    fun save(goal: KhatmGoal, days: Int) {
        viewModelScope.launch(background) { tracker.save(goal, days, now()) }
    }

    /** Ends the plan; what was heard stays in the listening history. */
    fun end() {
        viewModelScope.launch { settings.setKhatmPlan(null) }
    }

    /** Today's share: pauses it, goes on with it, or starts it where it was left. */
    fun playPause() {
        val status = uiState.value.status ?: return
        val playing = player.nowPlaying.value
        if (playing?.isPlaying == true && status.holds(playing)) {
            player.togglePlayPause()
        } else {
            viewModelScope.launch { listening.resumeOrPlay(status, settings.mode.first()) }
        }
    }

    private fun KhatmStatus.holds(playing: NowPlaying): Boolean = holds(playing.surah, playing.ayah)
}
