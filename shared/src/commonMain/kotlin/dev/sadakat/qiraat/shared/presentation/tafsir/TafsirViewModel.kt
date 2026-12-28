package dev.sadakat.qiraat.shared.presentation.tafsir

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.domain.model.WordByWord
import dev.sadakat.qiraat.core.domain.repository.AyahExplanation
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.Tafsir
import dev.sadakat.qiraat.core.domain.repository.TafsirLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.CoroutineContext

/**
 * What the ayahs from [firstAyah] to [lastAyah] mean; [text] is null where there is no explanation. It can be
 * read in [languages].
 */
data class TafsirUi(
    val surah: Int,
    val surahName: String,
    val firstAyah: Int,
    val lastAyah: Int,
    val arabic: String,
    val language: TafsirLanguage,
    val text: String?,
    val languages: List<TafsirLanguage> = TafsirLanguage.offered,
) {
    val hasPrevious: Boolean get() = firstAyah > 1
    val hasNext: Boolean get() = lastAyah < QuranMeta.ayahCount(surah)
}

/** The explanation of one ayah of [surah] after the other. */
class TafsirViewModel(
    private val surah: Int,
    private val quranText: QuranText,
    private val settings: QuranSettings,
    private val tafsir: Tafsir,
    private val background: CoroutineContext,
    private val languages: List<TafsirLanguage> = TafsirLanguage.offered,
) : ViewModel() {

    private val _sheet = MutableStateFlow<TafsirUi?>(null)

    /** The open explanation; null while the sheet is closed. */
    val sheet: StateFlow<TafsirUi?> = _sheet.asStateFlow()

    /** The language chosen on the sheet; until then the one the reader listens or reads in, if offered. */
    private var chosen: TafsirLanguage? = null
    private var loading: Job? = null

    fun open(ayah: Int) {
        loading?.cancel()
        loading = viewModelScope.launch {
            val language = chosen ?: ownLanguage()
            val explained = read { tafsir.explanations(surah, language) }
                ?.firstOrNull { ayah in it.firstAyah..it.lastAyah }
            val (first, last, text) = explained ?: AyahExplanation(ayah, ayah, "")
            _sheet.value = read {
                TafsirUi(
                    surah = surah,
                    surahName = quranText.surah(surah).nameEnglish,
                    firstAyah = first,
                    lastAyah = last,
                    arabic = quranText.ayahs(surah).subList(first - 1, last).joinToString(" ") { it.arabic },
                    language = language,
                    text = text.ifEmpty { null },
                    languages = languages,
                )
            }
        }
    }

    fun next() {
        _sheet.value?.takeIf { it.hasNext }?.let { open(it.lastAyah + 1) }
    }

    fun previous() {
        _sheet.value?.takeIf { it.hasPrevious }?.let { open(it.firstAyah - 1) }
    }

    fun setLanguage(language: TafsirLanguage) {
        chosen = language
        _sheet.value?.let { open(it.firstAyah) }
    }

    fun dismiss() {
        loading?.cancel()
        _sheet.value = null
    }

    private suspend fun ownLanguage(): TafsirLanguage {
        val mode = settings.mode.first()
        val readsBangla = mode == RecitationMode.ARABIC_BANGLA ||
            (mode == RecitationMode.ARABIC_ONLY && settings.readingPrefs.first().wordByWord == WordByWord.BANGLA)
        return if (readsBangla && TafsirLanguage.BANGLA in languages) TafsirLanguage.BANGLA else TafsirLanguage.ENGLISH
    }

    @Suppress("TooGenericExceptionCaught") // Whatever an asset fails with, the sheet says there is nothing.
    private suspend fun <T> read(block: suspend () -> T): T? = try {
        withContext(background) { block() }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}
