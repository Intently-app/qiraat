package dev.sadakat.qiraat.core.domain.translation

import dev.sadakat.qiraat.core.domain.model.Ayah
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.QuranText
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/** [text], with every ayah also in the translation the user chose to read, when it is on this phone. */
class TranslatedQuranText(
    private val text: QuranText,
    private val translations: Translations,
    private val settings: QuranSettings,
) : QuranText by text {

    override val editions: Flow<Any?> = combine(settings.translation, translations.states) { key, states ->
        key?.let { states[it] as? PackState.Downloaded }?.let { key to it.version }
    }.distinctUntilChanged()

    override suspend fun ayahs(surah: Int): List<Ayah> {
        val ayahs = text.ayahs(surah)
        val translated = settings.translation.first()?.let { translations.ayahs(it, surah) } ?: return ayahs
        return ayahs.mapIndexed { index, ayah -> ayah.copy(chosen = translated.getOrNull(index)) }
    }
}
