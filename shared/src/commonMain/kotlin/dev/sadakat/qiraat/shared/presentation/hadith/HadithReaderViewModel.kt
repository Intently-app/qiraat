package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One hadith, open to be read. */
data class HadithReaderUiState(
    val hadith: Hadith? = null,
    val language: HadithLanguage = HadithLanguage.ENGLISH,
    val fetch: Fetch = Fetch.LOADING,
)

class HadithReaderViewModel(private val id: Int, private val library: HadithLibrary, settings: QuranSettings) :
    ViewModel() {

    private val _uiState = MutableStateFlow(HadithReaderUiState())
    val uiState: StateFlow<HadithReaderUiState> = _uiState.asStateFlow()

    private val asked = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(settings.hadithLanguage, asked) { language, _ -> language }.collectLatest { language ->
                _uiState.update { it.copy(fetch = Fetch.LOADING) }
                val hadith = library.hadith(language, id)
                _uiState.value =
                    HadithReaderUiState(hadith, language, if (hadith == null) Fetch.FAILED else Fetch.HERE)
            }
        }
    }

    fun retry() = asked.update { it + 1 }
}
