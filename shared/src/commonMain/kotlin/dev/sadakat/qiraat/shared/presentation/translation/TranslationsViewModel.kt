package dev.sadakat.qiraat.shared.presentation.translation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.sadakat.qiraat.core.domain.model.TranslationPack
import dev.sadakat.qiraat.core.domain.model.TranslationPacks
import dev.sadakat.qiraat.core.domain.repository.PackState
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import dev.sadakat.qiraat.core.domain.repository.Translations
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TranslationRow(val pack: TranslationPack, val state: PackState)

data class TranslationsUiState(
    /** What is read; null for the recitation's own. */
    val chosen: TranslationPack? = null,
    val rows: List<TranslationRow> = TranslationPacks.all.map { TranslationRow(it, PackState.Absent) },
)

/** Which translation is read: a tap downloads one that isn't here yet, and reads it once it is. */
class TranslationsViewModel(private val translations: Translations, private val settings: QuranSettings) :
    ViewModel() {

    /** The pack to read as soon as it has come; a later choice replaces it. */
    private var waitingFor: String? = null

    init {
        viewModelScope.launch {
            translations.states.collect { states ->
                val key = waitingFor
                if (key != null && states[key] is PackState.Downloaded) {
                    waitingFor = null
                    settings.setTranslation(key)
                }
            }
        }
    }

    val uiState: StateFlow<TranslationsUiState> =
        combine(settings.translation, translations.states) { chosen, states ->
            TranslationsUiState(
                chosen = TranslationPacks.of(chosen),
                rows = TranslationPacks.all.map { TranslationRow(it, states[it.key] ?: PackState.Absent) },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), TranslationsUiState())

    fun checkForUpdates() {
        viewModelScope.launch { translations.checkForUpdates() }
    }

    /** Reads [pack], or with null the recitation's own translation. */
    fun choose(pack: TranslationPack?) {
        waitingFor = null
        when (pack?.let { translations.states.value[it.key] }) {
            null, PackState.Absent, PackState.Failed -> if (pack != null) {
                waitingFor = pack.key
                translations.download(pack)
                return
            }

            is PackState.Downloading -> {
                waitingFor = pack.key
                return
            }

            is PackState.Downloaded -> Unit
        }
        viewModelScope.launch { settings.setTranslation(pack?.key) }
    }

    fun update(pack: TranslationPack) = translations.download(pack)

    fun remove(pack: TranslationPack) {
        if (waitingFor == pack.key) waitingFor = null
        viewModelScope.launch {
            if (settings.translation.first() == pack.key) settings.setTranslation(null)
            translations.remove(pack)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
