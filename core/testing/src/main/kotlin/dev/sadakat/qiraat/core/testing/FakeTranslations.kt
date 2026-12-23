package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.model.QuranMeta
import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** [Translations] in memory: a download waits for [finish] or [fail]. */
class FakeTranslations(private val texts: (String, Int) -> List<TranslatedAyah>? = { _, _ -> null }) : Translations {

    override val states = MutableStateFlow<Map<String, PackState>>(emptyMap())
    var updateChecks = 0

    override fun download(pack: TranslationPack) = set(pack, PackState.Downloading(0, QuranMeta.SURAH_COUNT))

    fun finish(pack: TranslationPack, version: String = "1.0.0") = set(pack, PackState.Downloaded(version))

    fun fail(pack: TranslationPack) = set(pack, PackState.Failed)

    private fun set(pack: TranslationPack, state: PackState) = states.update { it + (pack.key to state) }

    override suspend fun remove(pack: TranslationPack) = states.update { it - pack.key }

    override suspend fun checkForUpdates() {
        updateChecks++
    }

    override suspend fun ayahs(key: String, surah: Int): List<TranslatedAyah>? =
        texts(key, surah).takeIf { states.value[key] is PackState.Downloaded }
}
