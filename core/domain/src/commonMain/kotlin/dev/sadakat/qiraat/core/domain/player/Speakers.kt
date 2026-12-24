package dev.sadakat.qiraat.core.domain.player

import kotlinx.coroutines.flow.StateFlow

/** A speaker or TV on the same network that can play the recitation. */
data class Speaker(val id: String, val name: String)

/** The [Speaker] in use; [ready] once it has answered. */
data class SpeakerInUse(val speaker: Speaker, val ready: Boolean)

/** The speakers and TVs in reach. While one is [inUse] and ready, the [QuranPlayer] plays there. */
interface Speakers {

    /** Those found so far; it fills while somebody [look]s. */
    val found: StateFlow<List<Speaker>>

    /** The one chosen; null while the phone itself plays. */
    val inUse: StateFlow<SpeakerInUse?>

    /** Searches the network for as long as it is collected into; costs power, so only while a list is shown. */
    suspend fun look()

    fun use(speaker: Speaker)

    /** Back to the phone. */
    fun leave()
}
