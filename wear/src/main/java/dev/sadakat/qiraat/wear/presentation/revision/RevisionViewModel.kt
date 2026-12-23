package dev.sadakat.qiraat.wear.presentation.revision

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.sadakat.qiraat.core.domain.hifz.HifzMark
import dev.sadakat.qiraat.core.domain.hifz.HifzTracker
import dev.sadakat.qiraat.core.domain.model.AyahRef
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.player.NowPlaying
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.repository.QuranText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/** The ayah to recite from memory. */
data class RevisionAyah(val ref: AyahRef, val surahName: String, val arabic: String, val before: String?)

data class RevisionUiState(
    val loaded: Boolean = false,
    /** Null once everything due is revised. */
    val ayah: RevisionAyah? = null,
    /** The words are shown, to check what was recited. */
    val shown: Boolean = false,
    /** Which ayah it is, from 1, of how many. */
    val number: Int = 0,
    val count: Int = 0,
    val isPlaying: Boolean = false,
    /** The day also asks for new ayahs, which are learnt on the phone. */
    val newWaiting: Boolean = false,
)

/**
 * Today's revision of the phone's memorising plan: each ayah recited from memory, then shown and marked. A
 * shaky one comes once more at the end, as practice; its mark stands. The marks go to the phone by `HifzSync`.
 */
@HiltViewModel
class RevisionViewModel @Inject constructor(
    private val tracker: HifzTracker,
    private val quranText: QuranText,
    private val player: QuranPlayer,
) : ViewModel() {

    private data class Turn(val ayah: Int, val again: Boolean = false)

    private data class Session(
        val turns: List<Turn>? = null,
        val index: Int = 0,
        val current: RevisionAyah? = null,
        val shown: Boolean = false,
        val newWaiting: Boolean = false,
    )

    private val session = MutableStateFlow(Session())

    init {
        viewModelScope.launch {
            val day = tracker.standing.first()?.day
            session.value = Session(day?.review.orEmpty().map(::Turn), newWaiting = day?.new?.isNotEmpty() == true)
            // Nobody recites from memory over a recitation: the listener's own waits.
            if (session.value.turns?.isNotEmpty() == true && player.nowPlaying.value?.isPlaying == true) {
                player.togglePlayPause()
            }
            bring()
        }
    }

    val uiState: StateFlow<RevisionUiState> = combine(session, player.nowPlaying) { session, playing ->
        val count = session.turns?.size ?: 0
        RevisionUiState(
            loaded = session.turns != null && (session.current != null || session.index >= count),
            ayah = session.current,
            shown = session.shown,
            number = session.index + 1,
            count = count,
            isPlaying = playing?.isPlaying == true && playing.isAt(session.current),
            newWaiting = session.newWaiting,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), RevisionUiState())

    fun show() = session.update { it.copy(shown = true) }

    fun playPause() {
        val ayah = session.value.current ?: return
        val playing = player.nowPlaying.value
        if (playing?.ended == false && playing.isAt(ayah)) {
            player.togglePlayPause()
        } else {
            val (surah, number) = ayah.ref
            player.playPassage(surah, number, number, RecitationMode.ARABIC_ONLY)
        }
    }

    /** How the ayah went; then the next one. */
    fun mark(mark: HifzMark) {
        val before = session.value
        val turn = before.turns?.getOrNull(before.index) ?: return
        // Between two ayahs a second tap marks nothing.
        if (!before.shown || before.current == null) return
        giveBack()
        session.value = before.copy(
            turns = if (mark == HifzMark.SHAKY) before.turns + turn.copy(again = true) else before.turns,
            index = before.index + 1,
            current = null,
            shown = false,
        )
        viewModelScope.launch {
            if (!turn.again) tracker.mark(turn.ayah, mark)
            bring()
        }
    }

    private suspend fun bring() {
        val turn = session.value.run { turns?.getOrNull(index) } ?: return
        val ref = QuranMeta.ayahRef(turn.ayah)
        val ayahs = quranText.ayahs(ref.surah)
        val ayah = RevisionAyah(
            ref = ref,
            surahName = quranText.surah(ref.surah).nameEnglish,
            arabic = ayahs[ref.ayah - 1].arabic,
            before = ayahs.getOrNull(ref.ayah - 2)?.arabic,
        )
        session.update { it.copy(current = ayah) }
    }

    private fun NowPlaying.isAt(ayah: RevisionAyah?) =
        isPassage && ayah != null && surah == ayah.ref.surah && this.ayah == ayah.ref.ayah

    /** The listener's own surah goes back into the player, paused where it was. */
    private fun giveBack() {
        if (player.nowPlaying.value?.isAt(session.value.current) == true) {
            player.stop()
            player.restoreLast(playWhenReady = false)
        }
    }

    override fun onCleared() = giveBack()

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
