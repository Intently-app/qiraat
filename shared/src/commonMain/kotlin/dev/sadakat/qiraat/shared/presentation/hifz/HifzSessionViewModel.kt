package dev.sadakat.qiraat.shared.presentation.hifz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.TranslationSource
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.WordPointer
import dev.sadakat.qiraat.core.domain.player.giveBackAfter
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Why an ayah is asked for: it is new, it is due, or it was shaky a moment ago. */
enum class HifzKind { NEW, REVIEW, AGAIN }

/** Where an ayah's turn is: heard with its words shown, recited with them hidden, then checked against them. */
enum class HifzPhase { LISTEN, RECITE, CHECK }

/** The ayah whose turn it is. */
data class HifzAyahUi(
    val ref: AyahRef,
    val surahName: String,
    val kind: HifzKind,
    val arabic: String,
    /** Its meaning, in the recitation's second language, or in English. */
    val translation: String?,
    /** Whose the translation is, where it was chosen. */
    val source: TranslationSource? = null,
    /** The ayah before it, to begin from; null for a surah's first. */
    val before: String?,
) {
    val firstWord: String get() = ArabicWords.ranges(arabic).firstOrNull()?.let(arabic::substring).orEmpty()
}

data class HifzSessionUiState(
    val isLoading: Boolean = true,
    /** Null once the session is done. */
    val ayah: HifzAyahUi? = null,
    val phase: HifzPhase = HifzPhase.LISTEN,
    /** The first word is given away while the rest is hidden. */
    val hinted: Boolean = false,
    /** Which ayah of the session it is, from 1, and how many there are. */
    val number: Int = 0,
    val count: Int = 0,
    val repeats: Int = 1,
    val isPlaying: Boolean = false,
    val learned: Int = 0,
    val reviewed: Int = 0,
) {
    val isDone: Boolean get() = !isLoading && ayah == null
}

/**
 * A day's memorising, an ayah at a time: revision first, then the new ones. A new ayah is heard its number
 * of times, every ayah is recited with its words hidden, shown, and marked by the learner. A shaky one comes
 * once more at the end; its mark stands, that is only practice.
 *
 * The recitation is played on the side, as Reels does: the listener's own surah is back in the player after.
 */
class HifzSessionViewModel(
    private val tracker: HifzTracker,
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val player: QuranPlayer,
) : ViewModel() {

    private data class Turn(val ayah: Int, val kind: HifzKind)

    private data class Session(
        val turns: List<Turn>? = null,
        val index: Int = 0,
        val current: HifzAyahUi? = null,
        val phase: HifzPhase = HifzPhase.LISTEN,
        val hinted: Boolean = false,
        val repeats: Int = 1,
        val learned: Int = 0,
        val reviewed: Int = 0,
    ) {
        /** How often a listen in this step plays: a new ayah its number of times, everything else once. */
        fun timesToHear(): Int = if (phase == HifzPhase.LISTEN && current?.kind == HifzKind.NEW) repeats else 1
    }

    private val session = MutableStateFlow(Session())

    /** The ayah last started here, while it is in the player. */
    private var started: AyahRef? = null
    private var startedTimes = 1

    init {
        viewModelScope.launch {
            val standing = tracker.standing.first()
            val turns = standing?.day?.run {
                review.map { Turn(it, HifzKind.REVIEW) } + new.map { Turn(it, HifzKind.NEW) }
            }.orEmpty()
            session.value = Session(
                turns = turns,
                repeats = standing?.plan?.repeats ?: 1,
                learned = standing?.day?.learned ?: 0,
                reviewed = standing?.day?.reviewed ?: 0,
            )
            begin()
        }
    }

    val uiState: StateFlow<HifzSessionUiState> = combine(session, player.nowPlaying) { session, playing ->
        HifzSessionUiState(
            isLoading = session.turns == null || (session.current == null && session.index < session.turns.size),
            ayah = session.current,
            phase = session.phase,
            hinted = session.hinted,
            number = session.index + 1,
            count = session.turns?.size ?: 0,
            repeats = session.timesToHear(),
            isPlaying = playing?.isActive == true && playing.isAt(session.current?.ref),
            learned = session.learned,
            reviewed = session.reviewed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), HifzSessionUiState())

    /** The word being recited; nothing while the words are hidden, or another surah plays. */
    val pointer: StateFlow<WordPointer> = combine(player.pointer, uiState) { pointer, state ->
        if (state.isPlaying && state.phase != HifzPhase.RECITE) pointer else WordPointer.Off
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), WordPointer.Off)

    fun playPause() {
        val state = session.value
        val ayah = state.current ?: return
        val playing = player.nowPlaying.value
        if (playing?.ended == false && playing.isAt(ayah.ref) && startedTimes == state.timesToHear()) {
            player.togglePlayPause()
        } else {
            play(ayah)
        }
    }

    /** Hides the words, to be recited without them. */
    fun hide() {
        pause()
        session.update { it.copy(phase = HifzPhase.RECITE, hinted = false) }
    }

    fun hint() = session.update { it.copy(hinted = true) }

    /** The words again, and the recitation with them. */
    fun listenAgain() {
        session.update { it.copy(phase = HifzPhase.LISTEN) }
        session.value.current?.let(::play)
    }

    fun show() = session.update { it.copy(phase = HifzPhase.CHECK) }

    /** How the ayah went; then the next one. */
    fun mark(mark: HifzMark) {
        val before = session.value
        val turn = before.turns?.getOrNull(before.index) ?: return
        // Between two ayahs a second tap marks nothing.
        if (before.phase != HifzPhase.CHECK || before.current == null) return
        pause()
        session.update {
            it.copy(
                turns = if (mark == HifzMark.SHAKY) before.turns + turn.copy(kind = HifzKind.AGAIN) else before.turns,
                index = before.index + 1,
                current = null,
                learned = it.learned + if (turn.kind == HifzKind.NEW) 1 else 0,
                reviewed = it.reviewed + if (turn.kind == HifzKind.REVIEW) 1 else 0,
            )
        }
        viewModelScope.launch {
            if (turn.kind != HifzKind.AGAIN) tracker.mark(turn.ayah, mark)
            begin()
        }
    }

    /** Brings the ayah whose turn it is; a new one is recited at once. */
    private suspend fun begin() {
        val state = session.value
        val turn = state.turns?.getOrNull(state.index) ?: return
        val ayah = ayahOf(turn)
        val phase = if (turn.kind == HifzKind.NEW) HifzPhase.LISTEN else HifzPhase.RECITE
        session.update { it.copy(current = ayah, phase = phase, hinted = false) }
        // Nobody recites from memory over a recitation: whatever plays, the listener's own surah too, waits.
        when {
            phase == HifzPhase.LISTEN -> play(ayah)
            player.nowPlaying.value?.isActive == true -> player.togglePlayPause()
        }
    }

    private suspend fun ayahOf(turn: Turn): HifzAyahUi {
        val ref = QuranMeta.ayahRef(turn.ayah)
        val ayahs = quranText.ayahs(ref.surah)
        val ayah = ayahs[ref.ayah - 1]
        val mode = settings.mode.first()
        return HifzAyahUi(
            ref = ref,
            surahName = quranText.surah(ref.surah).nameEnglish,
            kind = turn.kind,
            arabic = ayah.arabic,
            translation = ayah.meaning(mode),
            source = ayah.chosen?.source,
            before = ayahs.getOrNull(ref.ayah - 2)?.arabic,
        )
    }

    private fun play(ayah: HifzAyahUi) {
        started = ayah.ref
        startedTimes = session.value.timesToHear()
        val (surah, number) = ayah.ref
        player.playPassage(surah, number, number, RecitationMode.ARABIC_ONLY, times = startedTimes)
    }

    private fun pause() {
        val playing = player.nowPlaying.value
        // Not reciting now, it may still be on its way, the first time or once more: it must not begin after this.
        if (playing?.isActive == true && playing.isAt(started)) player.togglePlayPause() else giveBack()
    }

    private fun NowPlaying.isAt(ref: AyahRef?) = isPassage && ref != null && surah == ref.surah && ayah == ref.ayah

    /** The listener's own surah goes back into the player, paused where it was. */
    override fun onCleared() = giveBack()

    private fun giveBack() {
        started?.let { player.giveBackAfter(it.surah, it.ayah..it.ayah) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
