package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import dev.sadakat.qiraat.core.domain.repository.SavedPassage
import dev.sadakat.qiraat.core.domain.repository.SavedPassages
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** In-memory [SavedPassages], the most recent first, like the real one. */
class FakeSavedPassages(saved: List<SavedPassage> = emptyList()) : SavedPassages {

    override val saved = MutableStateFlow(saved)

    override suspend fun save(passage: ReelPassage, atMs: Long) {
        saved.update { list -> listOf(SavedPassage(passage, atMs)) + list.filterNot { it.passage.id == passage.id } }
    }

    override suspend fun remove(passage: ReelPassage) {
        saved.update { list -> list.filterNot { it.passage.id == passage.id } }
    }
}
