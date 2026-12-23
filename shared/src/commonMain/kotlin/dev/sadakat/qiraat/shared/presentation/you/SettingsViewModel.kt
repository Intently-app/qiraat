package dev.sadakat.qiraat.shared.presentation.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.ArabicTextSize
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.ReadingPrefs
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.ThemeMode
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.player.QuranPlayer
import dev.sadakat.qiraat.core.domain.player.requeueWith
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.voices
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val mode: RecitationMode = RecitationMode.ARABIC_BANGLA,
    val voices: Voices = Voices(),
    val prefs: ReadingPrefs = ReadingPrefs(),
    /** Whether the next surah begins when one ends. */
    val playOn: Boolean = true,
    /** The translation to read; null for the recitation's own. */
    val translation: TranslationPack? = null,
)

/**
 * Every setting, in one place under You: listening (the mode, whose voice, playing
 * on to the next surah), reading (size,
 * meaning, following along, word by word) and appearance (night or dawn, motion). Each applies at
 * once; a change to what plays re-queues the recitation at the same ayah, playing or paused as it was.
 */
@Suppress("TooManyFunctions") // One setter per setting, each a one-liner on the settings.
class SettingsViewModel(private val settings: QuranSettings, private val player: QuranPlayer) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> =
        combine(
            settings.mode,
            settings.voices,
            settings.readingPrefs,
            settings.playOn,
            settings.translation.map(TranslationPacks::of),
            ::SettingsUiState,
        ).stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SettingsUiState())

    fun setMode(mode: RecitationMode) {
        viewModelScope.launch {
            settings.setMode(mode)
            player.nowPlaying.value?.let { current ->
                if (current.mode !=
                    mode
                ) {
                    player.play(current.surah, current.ayah, mode, playWhenReady = current.isPlaying)
                }
            }
        }
    }

    fun setBanglaVoice(voice: BanglaVoice) {
        viewModelScope.launch {
            settings.setBanglaVoice(voice)
            player.requeueWith(settings.voices.first())
        }
    }

    fun setArabicReciter(reciter: ArabicReciter) {
        viewModelScope.launch {
            settings.setArabicReciter(reciter)
            player.requeueWith(settings.voices.first())
        }
    }

    fun setPlayOn(on: Boolean) {
        viewModelScope.launch { settings.setPlayOn(on) }
    }

    fun setArabicTextSize(size: ArabicTextSize) = update { it.copy(arabicTextSize = size) }

    fun setShowTranslation(show: Boolean) = update { it.copy(showTranslation = show) }

    fun setFollowAlong(follow: Boolean) = update { it.copy(followAlong = follow) }

    fun setWordByWord(language: WordByWord) = update { it.copy(wordByWord = language) }

    fun setTajweed(on: Boolean) = update { it.copy(tajweed = on) }

    fun setThemeMode(mode: ThemeMode) = update { it.copy(themeMode = mode) }

    fun setReduceMotion(reduce: Boolean) = update { it.copy(reduceMotion = reduce) }

    private fun update(transform: (ReadingPrefs) -> ReadingPrefs) {
        viewModelScope.launch { settings.updateReadingPrefs(transform) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
