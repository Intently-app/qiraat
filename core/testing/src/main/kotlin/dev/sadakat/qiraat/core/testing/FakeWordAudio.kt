package dev.sadakat.qiraat.core.testing

import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import dev.sadakat.qiraat.core.domain.player.QuranWord
import dev.sadakat.qiraat.core.domain.player.WordAudio
import kotlinx.coroutines.flow.MutableStateFlow

/** [WordAudio] that records what it says; [finish] ends the word being said. */
class FakeWordAudio : WordAudio {

    data class SayCall(val word: QuranWord, val fileId: String, val spanMs: LongRange)

    val sayCalls = mutableListOf<SayCall>()
    override val saying = MutableStateFlow<QuranWord?>(null)

    override fun say(word: QuranWord, file: QuranAudioUrls.AudioFile, spanMs: LongRange) {
        sayCalls += SayCall(word, file.id, spanMs)
        saying.value = word
    }

    fun finish() = stop()

    override fun stop() {
        saying.value = null
    }
}
