package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.player.Speaker
import dev.sadakat.qiraat.core.domain.player.SpeakerInUse
import dev.sadakat.qiraat.core.domain.player.Speakers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/** [Speakers] that answer when the test says so ([answer]). */
class FakeSpeakers(found: List<Speaker> = emptyList()) : Speakers {

    override val found = MutableStateFlow(found)
    override val inUse = MutableStateFlow<SpeakerInUse?>(null)

    /** Whether somebody is looking for speakers now. */
    var looking = false
        private set

    override suspend fun look() {
        looking = true
        try {
            awaitCancellation()
        } finally {
            looking = false
        }
    }

    override fun use(speaker: Speaker) {
        inUse.value = SpeakerInUse(speaker, ready = false)
    }

    fun answer() {
        inUse.value = inUse.value?.copy(ready = true)
    }

    override fun leave() {
        inUse.value = null
    }
}
