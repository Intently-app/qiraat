package dev.sadakat.qiraat.shared.presentation.hadith

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.hadith.Hadith
import dev.sadakat.qiraat.core.domain.hadith.HadithLanguage
import dev.sadakat.qiraat.core.domain.hadith.HadithOfTheDay
import dev.sadakat.qiraat.core.domain.hadith.HadithSearch
import dev.sadakat.qiraat.core.domain.hadith.HadithTitle
import dev.sadakat.qiraat.core.domain.hadith.HadithTopic
import dev.sadakat.qiraat.core.domain.repository.HadithLibrary
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** Whether something asked for is on its way, here, or not to be had now. */
enum class Fetch { LOADING, HERE, FAILED }

/** What the hadith's front page shows. */
data class HadithUiState(
    val language: HadithLanguage = HadithLanguage.ENGLISH,
    val topics: List<HadithTopic> = emptyList(),
    val topicsFetch: Fetch = Fetch.LOADING,
    /** Today's hadith once it is here. A day without one leaves its place out. */
    val today: Hadith? = null,
    val todayFetch: Fetch = Fetch.LOADING,
    val query: String = "",
    val results: List<HadithTitle> = emptyList(),
    val searchFetch: Fetch = Fetch.LOADING,
) {
    val isSearching: Boolean get() = query.isNotBlank()
}

/** The language the hadith are read in: the one that follows the recitation. */
internal val QuranSettings.hadithLanguage
    get() = mode.map { HadithLanguage.of(it.translation) }.distinctUntilChanged()

/** The front page: a hadith for today, the widest topics, and a search over every title, done on the phone. */
class HadithViewModel(
    private val library: HadithLibrary,
    private val settings: QuranSettings,
    private val today: () -> Long,
    private val background: CoroutineContext,
) : ViewModel() {

    private val _uiState = MutableStateFlow(HadithUiState())
    val uiState: StateFlow<HadithUiState> = _uiState.asStateFlow()

    /** Every hadith's title, once a search needed them. */
    private var titles: List<HadithTitle>? = null
    private var loading: Job? = null
    private var search: Job? = null

    init {
        viewModelScope.launch {
            settings.hadithLanguage.collect { language ->
                titles = null
                _uiState.update { state -> HadithUiState(language, query = state.query) }
                load()
                if (_uiState.value.isSearching) search()
            }
        }
    }

    fun retry() {
        val state = _uiState.value
        if (state.topicsFetch == Fetch.FAILED) {
            load()
        } else if (state.todayFetch == Fetch.FAILED) {
            loading = viewModelScope.launch { loadToday(settings.hadithLanguage.first()) }
        }
        if (_uiState.value.isSearching) search()
    }

    fun search(query: String) {
        _uiState.update { it.copy(query = query) }
        search()
    }

    private fun load() {
        loading?.cancel()
        _uiState.update { it.copy(topicsFetch = Fetch.LOADING) }
        loading = viewModelScope.launch {
            val language = settings.hadithLanguage.first()
            val widest = library.topics(language)?.filter { it.parent == null }
            _uiState.update {
                it.copy(
                    topics = widest.orEmpty(),
                    topicsFetch = if (widest == null) Fetch.FAILED else Fetch.HERE,
                )
            }
            if (widest != null) loadToday(language)
        }
    }

    /** The day's hadith: the first of its candidates that the source grades authentic. */
    private suspend fun loadToday(language: HadithLanguage) {
        _uiState.update { it.copy(todayFetch = Fetch.LOADING) }
        val candidates = library.titles(language, HadithOfTheDay.TOPIC)?.let { HadithOfTheDay.candidates(it, today()) }
        var allThere = candidates != null
        val chosen = candidates.orEmpty().firstNotNullOfOrNull { candidate ->
            val hadith = library.hadith(language, candidate.id)
            if (hadith == null) allThere = false
            hadith?.takeIf { it.isAuthentic }
        }
        val fetch = if (chosen != null || allThere) Fetch.HERE else Fetch.FAILED
        _uiState.update { it.copy(today = chosen, todayFetch = fetch) }
    }

    private fun search() {
        search?.cancel()
        val query = _uiState.value.query
        if (query.isBlank()) {
            _uiState.update { it.copy(results = emptyList(), searchFetch = Fetch.LOADING) }
            return
        }
        if (titles == null) _uiState.update { it.copy(results = emptyList(), searchFetch = Fetch.LOADING) }
        search = viewModelScope.launch {
            val all = titles ?: allTitles()?.also { titles = it }
            val found = withContext(background) { HadithSearch.find(all.orEmpty(), query) }
            _uiState.update {
                it.copy(results = found, searchFetch = if (all == null) Fetch.FAILED else Fetch.HERE)
            }
        }
    }

    /** Every title there is: those of the widest topics, which hold all the others. */
    private suspend fun allTitles(): List<HadithTitle>? {
        val language = settings.hadithLanguage.first()
        val widest = library.topics(language)?.filter { it.parent == null } ?: return null
        return widest.flatMap { library.titles(language, it.id) ?: return null }.distinctBy { it.id }
    }
}
