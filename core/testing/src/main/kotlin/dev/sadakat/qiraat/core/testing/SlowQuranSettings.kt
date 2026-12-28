package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.repository.QuranSettings
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow

/** [settings] on a slow phone: whoever asks for the voices, as a player does for each queue, waits for [ready]. */
class SlowQuranSettings(private val settings: FakeQuranSettings) : QuranSettings by settings {

    /** What the next question waits for; questions asked before keep waiting for theirs. */
    var ready = CompletableDeferred<Unit>()

    override val banglaVoice: Flow<BanglaVoice> = flow {
        ready.await()
        emitAll(settings.banglaVoice)
    }
}
