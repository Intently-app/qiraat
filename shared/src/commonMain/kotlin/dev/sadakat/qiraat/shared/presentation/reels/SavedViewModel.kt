package dev.sadakat.qiraat.shared.presentation.reels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One saved passage in the list: where it is, and its opening words. */
data class SavedRowUi(val passage: ReelPassage, val surahName: String, val opening: String)

/** The saved passages, the most recent first; null while loading. */
data class SavedUiState(val rows: List<SavedRowUi>? = null)

/** The passages saved from Reels. */
class SavedViewModel(private val savedPassages: SavedPassages, private val quranText: QuranText) : ViewModel() {

    val uiState: StateFlow<SavedUiState> = savedPassages.saved
        .map { saved ->
            val names = runCatching {
                quranText.surahs().associate { it.number to it.nameEnglish }
            }.getOrDefault(emptyMap())
            SavedUiState(
                saved.map { item ->
                    val passage = item.passage
                    val opening = runCatching {
                        quranText.ayahs(passage.surah).first { it.number == passage.from }.arabic
                    }.getOrDefault("")
                    SavedRowUi(passage, names[passage.surah] ?: passage.surah.toString(), opening)
                },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SavedUiState())

    fun remove(passage: ReelPassage) {
        viewModelScope.launch { savedPassages.remove(passage) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
