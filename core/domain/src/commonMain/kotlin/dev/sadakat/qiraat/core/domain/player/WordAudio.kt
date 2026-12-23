package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.audio.QuranAudioUrls
import kotlinx.coroutines.flow.StateFlow

/** One word of the Quran: [word] counts from 0, as in [dev.sadakat.qiraat.core.domain.model.ArabicWords]. */
data class QuranWord(val surah: Int, val ayah: Int, val word: Int)

/**
 * Says a single word, apart from the [QuranPlayer]: neither the surah's place nor what has been heard
 * knows of it. The files are the recitation's own, downloaded or streamed.
 */
interface WordAudio {

    /** The word being said; null in silence. */
    val saying: StateFlow<QuranWord?>

    /** Says [word], which [file] recites during [spanMs]; one still being said gives way. */
    fun say(word: QuranWord, file: QuranAudioUrls.AudioFile, spanMs: LongRange)

    fun stop()
}
