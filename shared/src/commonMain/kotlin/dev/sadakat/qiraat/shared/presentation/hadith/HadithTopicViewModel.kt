package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One topic: the narrower ones in it, then all its hadith. */
data class HadithTopicUiState(
    val language: HadithLanguage = HadithLanguage.ENGLISH,
    val name: String = "",
    val topics: List<HadithTopic> = emptyList(),
    val titles: List<HadithTitle> = emptyList(),
    val fetch: Fetch = Fetch.LOADING,
)

class HadithTopicViewModel(private val topic: Int, private val library: HadithLibrary, settings: QuranSettings) :
    ViewModel() {

    private val _uiState = MutableStateFlow(HadithTopicUiState())
    val uiState: StateFlow<HadithTopicUiState> = _uiState.asStateFlow()

    private val asked = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            combine(settings.hadithLanguage, asked) { language, _ -> language }.collectLatest { language ->
                _uiState.update { it.copy(fetch = Fetch.LOADING) }
                val topics = library.topics(language)
                val titles = library.titles(language, topic)
                _uiState.value = HadithTopicUiState(
                    language = language,
                    name = topics?.find { it.id == topic }?.name.orEmpty(),
                    topics = topics.orEmpty().filter { it.parent == topic },
                    titles = titles.orEmpty().distinctBy { it.id },
                    fetch = if (topics == null || titles == null) Fetch.FAILED else Fetch.HERE,
                )
            }
        }
    }

    fun retry() = asked.update { it + 1 }
}
