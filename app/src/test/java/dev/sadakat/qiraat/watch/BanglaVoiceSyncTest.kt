package dev.sadakat.qiraat.watch

import dev.sadakat.qiraat.core.domain.model.ArabicReciter
import dev.sadakat.qiraat.core.domain.model.BanglaVoice
import dev.sadakat.qiraat.core.domain.model.Voices
import dev.sadakat.qiraat.core.testing.FakeQuranSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BanglaVoiceSyncTest {

    private val settings = FakeQuranSettings()
    private val channel = RecordingChannel()
    private val sync = BanglaVoiceSync(settings, channel)

    @Test
    fun `the stored voice goes out once at start, and again on every change`() = runTest {
        sync.start(backgroundScope)
        runCurrent()
        assertEquals(listOf(Voices()), channel.voices)

        settings.banglaVoice.value = BanglaVoice.SAYED_ISMAT_TOHA
        runCurrent()
        assertEquals(listOf(Voices(), Voices(bangla = BanglaVoice.SAYED_ISMAT_TOHA)), channel.voices)

        settings.banglaVoice.value = BanglaVoice.SAYED_ISMAT_TOHA // The same voice: no second item.
        runCurrent()
        assertEquals(listOf(Voices(), Voices(bangla = BanglaVoice.SAYED_ISMAT_TOHA)), channel.voices)
    }

    @Test
    fun `the reciter goes out too`() = runTest {
        sync.start(backgroundScope)
        runCurrent()

        settings.arabicReciter.value = ArabicReciter.HUSARY
        runCurrent()

        assertEquals(listOf(Voices(), Voices(arabic = ArabicReciter.HUSARY)), channel.voices)
    }

    @Test
    fun `a voice picked before the app started still goes out`() = runTest {
        settings.banglaVoice.value = BanglaVoice.SHAREEF_BAEZEED_MAHMOOD

        sync.start(backgroundScope)
        runCurrent()

        assertEquals(listOf(Voices(bangla = BanglaVoice.SHAREEF_BAEZEED_MAHMOOD)), channel.voices)
    }

    /** [BanglaVoiceSyncChannel] test double: records every voice it was told to publish. */
    private class RecordingChannel : BanglaVoiceSyncChannel {

        val voices = mutableListOf<Voices>()

        override suspend fun publish(voices: Voices) {
            this.voices += voices
        }
    }
}
