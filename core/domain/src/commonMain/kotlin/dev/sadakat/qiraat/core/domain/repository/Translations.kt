package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.model.TranslatedAyah
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import kotlinx.coroutines.flow.StateFlow

/** Whether a [TranslationPack] is on this phone. */
sealed interface PackState {
    data object Absent : PackState

    /** [done] of [of] surahs are here. */
    data class Downloading(val done: Int, val of: Int) : PackState

    /** The last download stopped; the surahs that came are kept for the next try. */
    data object Failed : PackState

    /** [version] is the publisher's; [hasUpdate] once a newer one was seen. */
    data class Downloaded(val version: String, val hasUpdate: Boolean = false) : PackState
}

/** The translations on this phone, and fetching them. */
interface Translations {

    /** By [TranslationPack.key]; a pack that isn't there is [PackState.Absent]. */
    val states: StateFlow<Map<String, PackState>>

    /** Fetches the pack, or its newer version; the one that is here stays readable meanwhile. */
    fun download(pack: TranslationPack)

    suspend fun remove(pack: TranslationPack)

    /** Asks the publisher whether what is here is still current; quietly nothing without a network. */
    suspend fun checkForUpdates()

    /** Every ayah of [surah] in the pack with [key]; null when it isn't here. */
    suspend fun ayahs(key: String, surah: Int): List<TranslatedAyah>?
}
