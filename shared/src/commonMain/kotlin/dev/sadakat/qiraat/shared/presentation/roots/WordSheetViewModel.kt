package dev.sadakat.qiraat.shared.presentation.roots

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.ArabicWords
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.model.WordGrammar
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.WordMeanings
import dev.sadakat.qiraat.core.domain.repository.WordRoots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/** Another place a word's root occurs: the words around it, with where in [arabic] it stands. */
data class RootPlace(
    val word: QuranWord,
    val surahName: String,
    val arabic: String,
    val range: IntRange,
    val meaning: String?,
)

/** The word looked at, and where else its root occurs; [grammar] is null until read. */
data class WordSheetUi(
    val word: QuranWord,
    val surahName: String,
    val arabic: String,
    val meaning: String?,
    val wordCount: Int,
    val grammar: WordGrammar? = null,
    /** How many other words of the Quran share the root; null while that isn't known. */
    val placeCount: Int? = null,
    /** The first of them; more come with [WordSheetViewModel.showMore]. */
    val places: List<RootPlace> = emptyList(),
)

/** One word of the Quran: its root and form, and the other places the root occurs. */
class WordSheetViewModel(
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val wordMeanings: WordMeanings,
    private val wordRoots: WordRoots,
    private val background: CoroutineContext,
) : ViewModel() {

    private val _sheet = MutableStateFlow<WordSheetUi?>(null)

    /** The open word; null while the sheet is closed. */
    val sheet: StateFlow<WordSheetUi?> = _sheet.asStateFlow()

    private var loading: Job? = null
    private var elsewhere: List<QuranWord> = emptyList()

    fun open(word: QuranWord) {
        loading?.cancel()
        elsewhere = emptyList()
        loading = viewModelScope.launch {
            val opened = read { wordSheet(word) } ?: return@launch
            _sheet.value = opened
            val grammar = read { wordRoots.grammar(word.surah)[word.ayah]?.getOrNull(word.word) } ?: return@launch
            _sheet.value = opened.copy(grammar = grammar)
            val root = grammar.root ?: return@launch
            elsewhere = read { wordRoots.places(root) - word } ?: return@launch
            _sheet.update { it?.copy(placeCount = elsewhere.size) }
            addPlaces()
        }
    }

    /** Goes to the ayah's word [by] places on from the open one; false if there is none. */
    fun step(by: Int): Boolean {
        val open = _sheet.value ?: return false
        val next = open.word.word + by
        if (next !in 0 until open.wordCount) return false
        open(open.word.copy(word = next))
        return true
    }

    fun showMore() {
        if (loading?.isActive != true) loading = viewModelScope.launch { addPlaces() }
    }

    fun dismiss() {
        loading?.cancel()
        _sheet.value = null
    }

    private suspend fun addPlaces() {
        val shown = _sheet.value?.places?.size ?: return
        val next = read { elsewhere.drop(shown).take(PLACES_AT_A_TIME).map { placeOf(it) } }.orEmpty()
        _sheet.update { it?.copy(places = it.places + next) }
    }

    private suspend fun wordSheet(word: QuranWord): WordSheetUi {
        val arabic = arabicOf(word)
        val words = ArabicWords.ranges(arabic)
        return WordSheetUi(
            word = word,
            surahName = quranText.surah(word.surah).nameEnglish,
            arabic = arabic.substring(words[word.word]),
            meaning = meaningOf(word),
            wordCount = words.size,
        )
    }

    private suspend fun placeOf(word: QuranWord): RootPlace {
        val arabic = arabicOf(word)
        val words = ArabicWords.ranges(arabic)
        val first = maxOf(0, word.word - WORDS_AROUND)
        val last = minOf(words.lastIndex, word.word + WORDS_AROUND)
        val before = if (first > 0) ELLIPSIS else ""
        val after = if (last < words.lastIndex) ELLIPSIS.reversed() else ""
        val start = words[first].first
        val range = words[word.word]
        val shift = before.length - start
        return RootPlace(
            word = word,
            surahName = quranText.surah(word.surah).nameEnglish,
            arabic = before + arabic.substring(start, words[last].last + 1) + after,
            range = range.first + shift..range.last + shift,
            meaning = meaningOf(word),
        )
    }

    private suspend fun arabicOf(word: QuranWord): String = quranText.ayahs(word.surah)[word.ayah - 1].arabic

    /** In the word-by-word language, or English while word by word is off. */
    private suspend fun meaningOf(word: QuranWord): String? {
        val chosen = settings.readingPrefs.first().wordByWord
        val language = if (chosen == WordByWord.OFF) WordByWord.ENGLISH else chosen
        return read { wordMeanings.meanings(word.surah, language)[word.ayah]?.getOrNull(word.word) }
            ?.takeIf { it.isNotBlank() }
    }

    /** What [block] reads, or null if it can't be read: the sheet then does without it. */
    @Suppress("TooGenericExceptionCaught") // Whatever an asset or a pack fails with, the rest still helps.
    private suspend fun <T> read(block: suspend () -> T): T? = try {
        withContext(background) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val PLACES_AT_A_TIME = 20
        const val WORDS_AROUND = 3
        const val ELLIPSIS = "… "
    }
}
