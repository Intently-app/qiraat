package dev.sadakat.qiraat.core.domain.repository

import dev.sadakat.qiraat.core.domain.model.Track

/**
 * The phone's link to the Qira'at watch app (Wear OS, through Google Play services on Android; an
 * iPhone has none, so there it is never reachable).
 */
interface WatchConnection {

    /** True if a watch with the Qira'at app installed is currently reachable. */
    suspend fun isWatchReachable(): Boolean

    /**
     * Asks every reachable watch to download [surah] for [tracks].
     * Returns the number of watches the request reached; fails if none did.
     */
    suspend fun sendDownload(surah: Int, tracks: List<Track>): Result<Int>
}
