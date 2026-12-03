package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.reels.ReelPassage
import kotlinx.coroutines.flow.Flow

/** A passage the user kept from Reels, and when (epoch ms). */
data class SavedPassage(val passage: ReelPassage, val savedAt: Long)

/** The passages the user saved from Reels, kept on the device. */
interface SavedPassages {

    /** Everything saved, the most recent first; updates as passages are saved and removed. */
    val saved: Flow<List<SavedPassage>>

    /** Keeps [passage], saved at [atMs] (epoch ms); saving it again moves it to the top. */
    suspend fun save(passage: ReelPassage, atMs: Long)

    /** Forgets [passage]; a no-op if it wasn't saved. */
    suspend fun remove(passage: ReelPassage)
}
