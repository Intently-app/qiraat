package dev.sadakat.qiraat.core.domain.player

import dev.sadakat.qiraat.core.domain.model.RecitationMode
import dev.sadakat.qiraat.core.testing.FakeQuranPlayer
import dev.sadakat.qiraat.core.testing.FakeSpeakers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HandoverQuranPlayerTest {

    private val phone = FakeQuranPlayer()
    private val speaker = FakeQuranPlayer()
    private val speakers = FakeSpeakers()
    private val kitchen = Speaker("k", "Kitchen")

    private fun handover(test: TestScope.(QuranPlayer) -> Unit) = runTest(UnconfinedTestDispatcher()) {
        test(HandoverQuranPlayer(phone, speaker, speakers, backgroundScope))
    }

    private fun connect() {
        speakers.use(kitchen)
        speakers.answer()
    }

    @Test
    fun `the phone plays until the speaker has answered`() = handover { player ->
        player.play(2, 5, RecitationMode.ARABIC_ONLY)
        speakers.use(kitchen)
        assertEquals(5, phone.nowPlaying.value?.ayah)
        assertNull(speaker.nowPlaying.value)
    }

    @Test
    fun `the speaker goes on where the phone was, with its sleep timer, and the phone falls silent`() =
        handover { player ->
            player.play(2, 5, RecitationMode.ARABIC_ONLY)
            phone.sleepTimer.value = SleepTimerStatus.Counting(90_000)
            connect()
            assertNull(phone.nowPlaying.value)
            assertEquals(2 to 5, player.nowPlaying.value?.let { it.surah to it.ayah })
            assertTrue(speaker.nowPlaying.value!!.isPlaying)
            assertEquals(SleepOption.Minutes(2), speaker.sleepOption)
            player.nextAyah()
            assertEquals(6, speaker.nowPlaying.value?.ayah)
        }

    @Test
    fun `leaving the speaker brings the place back to the phone, paused`() = handover { player ->
        connect()
        player.play(2, 5, RecitationMode.ARABIC_ONLY)
        speakers.leave()
        assertNull(speaker.nowPlaying.value)
        assertEquals(5, phone.nowPlaying.value?.ayah)
        assertFalse(phone.nowPlaying.value!!.isPlaying)
    }

    @Test
    fun `a passage stays behind`() = handover { player ->
        player.playPassage(2, 5, 6, RecitationMode.ARABIC_ONLY)
        connect()
        assertNull(player.nowPlaying.value)
        assertNull(phone.nowPlaying.value)
    }
}
