package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.hifz.HifzDay
import dev.sadakat.qiraat.core.domain.hifz.HifzPlan
import dev.sadakat.qiraat.core.domain.hifz.HifzSchedule
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.khatm.KhatmGoal
import dev.sadakat.qiraat.core.domain.model.Surah
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class HifzUiState(
    val isLoading: Boolean = true,
    val plan: HifzPlan? = null,
    /** What today asks for; null without a plan. */
    val day: HifzDay? = null,
    /** What tomorrow will ask for if today is left as it is now. */
    val tomorrow: HifzDay? = null,
    val surahs: List<Surah> = emptyList(),
) {
    val hasPlan: Boolean get() = plan != null
}

/** The memorising plan on Home: what today asks for, and making, changing or ending the plan. */
class HifzViewModel(private val tracker: HifzTracker, quranText: QuranText, private val now: () -> Long) :
    ViewModel() {

    private val surahs = flow { emit(quranText.surahs()) }.catch { emit(emptyList()) }

    val uiState: StateFlow<HifzUiState> = combine(tracker.standing, surahs) { standing, surahs ->
        HifzUiState(
            isLoading = false,
            plan = standing?.plan,
            day = standing?.day,
            tomorrow = standing?.run { HifzSchedule.day(plan, today + 1) },
            surahs = surahs,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HifzUiState())

    fun save(goal: KhatmGoal, newPerDay: Int, repeats: Int, lastSurahFirst: Boolean) {
        viewModelScope.launch { tracker.save(goal, newPerDay, repeats, lastSurahFirst, now()) }
    }

    fun end() {
        viewModelScope.launch { tracker.end() }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
